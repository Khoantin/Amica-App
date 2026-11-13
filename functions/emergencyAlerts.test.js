const test = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const vm = require("node:vm");

const REQUEST_ID = "12345678-1234-4123-8123-123456789abc";
const EVENT_PATH = `emergencyEvents/sender_${REQUEST_ID}`;

class HttpsError extends Error {
  constructor(code, message) {
    super(message);
    this.code = code;
  }
}

function fixture() {
  const records = new Map([
    ["users/sender", {accountStatus: "active"}],
    ["users/sender/emergencySettings/preset", {
      message: "TEST: Please check on me.",
      receiveInApp: false,
    }],
    ["users/sender/trustedContacts/contact1", {
      linkedUserId: "recipient",
      emergencyContact: true,
      emergencyInAppOptIn: true,
    }],
    ["users/recipient", {accountStatus: "active"}],
    ["users/recipient/emergencySettings/preset", {
      message: "My preset",
      receiveInApp: true,
    }],
  ]);

  function reference(documentPath) {
    return {
      path: documentPath,
      collection(name) {
        return {
          doc(id) {
            return reference(`${documentPath}/${name}/${id}`);
          },
        };
      },
    };
  }

  const db = {
    collection(name) {
      return {
        doc(id) {
          return reference(`${name}/${id}`);
        },
      };
    },

    async runTransaction(callback) {
      const pending = [];

      const transaction = {
        async get(ref) {
          const value = records.get(ref.path);
          return {
            exists: records.has(ref.path),
            data: () => value,
            get: (field) => value?.[field],
          };
        },
        create(ref, value) {
          pending.push({kind: "create", path: ref.path, value});
        },
        set(ref, value) {
          pending.push({kind: "set", path: ref.path, value});
        },
      };

      const result = await callback(transaction);

      // Validate before committing any buffered writes.
      for (const write of pending) {
        if (write.kind === "create" && records.has(write.path)) {
          throw new Error("Document already exists.");
        }
      }

      for (const write of pending) {
        records.set(write.path, write.value);
      }

      return result;
    },
  };

  const sandbox = {
    exports: {},
    Buffer,
    require(name) {
      if (name === "firebase-functions/v2/https") {
        return {
          onCall: (_options, handler) => handler,
          HttpsError,
        };
      }

      if (name === "firebase-admin/firestore") {
        return {
          getFirestore: () => db,
          FieldValue: {
            serverTimestamp: () => ({toMillis: () => Date.now()}),
          },
        };
      }

      if (name === "firebase-functions/logger") {
        return {error() {}};
      }

      throw new Error(`Unexpected import: ${name}`);
    },
  };

  vm.runInNewContext(
    fs.readFileSync(path.join(__dirname, "emergencyAlerts.js"), "utf8"),
    sandbox,
    {filename: "emergencyAlerts.js"}
  );

  const handler = sandbox.exports.sendEmergencyInAppAlert;

  return {
    records,
    send: (overrides = {}) => handler({
      auth: {uid: "sender"},
      data: {
        requestId: REQUEST_ID,
        contactIds: ["contact1"],
      },
      ...overrides,
    }),
  };
}

async function expectDenied(f, expectedCode, overrides = {}) {
  const before = [...f.records.entries()];

  await assert.rejects(
    () => f.send(overrides),
    (error) => error.code === expectedCode
  );

  assert.deepEqual([...f.records.entries()], before);
}

test("valid request creates an event and one private notification", async () => {
  const f = fixture();
  const result = await f.send();

  assert.equal(result.inAppRecordCount, 1);
  assert.equal(result.duplicate, false);

  const event = f.records.get(EVENT_PATH);
  assert.equal(event.ownerId, "sender");
  assert.equal(event.triggerType, "emergency_button");
  assert.equal(event.message, "TEST: Please check on me.");

  const notification = f.records.get(
    `users/recipient/emergencyNotifications/sender_${REQUEST_ID}`
  );

  assert.equal(notification.read, false);
  assert.equal(notification.senderUid, "sender");
  assert.equal(notification.message, event.message);
});

test("signed-out sender is denied without writes", async () => {
  await expectDenied(fixture(), "unauthenticated", {auth: null});
});

test("inactive sender is denied without writes", async () => {
  const f = fixture();
  f.records.set("users/sender", {accountStatus: "inactive"});
  await expectDenied(f, "permission-denied");
});

test("contact outside sender's contact list is denied", async () => {
  const f = fixture();
  await expectDenied(f, "failed-precondition", {
    data: {requestId: REQUEST_ID, contactIds: ["someoneElse"]},
  });
});

test("contact must be designated for emergencies", async () => {
  const f = fixture();
  f.records.get("users/sender/trustedContacts/contact1")
    .emergencyContact = false;
  await expectDenied(f, "failed-precondition");
});

test("sender must enable the contact's in-app channel", async () => {
  const f = fixture();
  f.records.get("users/sender/trustedContacts/contact1")
    .emergencyInAppOptIn = false;
  await expectDenied(f, "failed-precondition");
});

test("recipient must enable receiving in-app alerts", async () => {
  const f = fixture();
  f.records.get("users/recipient/emergencySettings/preset")
    .receiveInApp = false;
  await expectDenied(f, "failed-precondition");
});

test("inactive recipient is denied without writes", async () => {
  const f = fixture();
  f.records.set("users/recipient", {accountStatus: "inactive"});
  await expectDenied(f, "failed-precondition");
});

test("blank preset message is denied", async () => {
  const f = fixture();
  f.records.get("users/sender/emergencySettings/preset").message = " ";
  await expectDenied(f, "failed-precondition");
});

test("retrying the same request does not create more records", async () => {
  const f = fixture();
  await f.send();
  const before = [...f.records.entries()];

  const retry = await f.send();

  assert.equal(retry.duplicate, true);
  assert.deepEqual([...f.records.entries()], before);
});

test("reusing a request ID with different contacts is denied", async () => {
  const f = fixture();
  await f.send();

  await expectDenied(f, "failed-precondition", {
    data: {requestId: REQUEST_ID, contactIds: ["differentContact"]},
  });
});

test("a new alert during the cooldown is denied", async () => {
  const f = fixture();
  await f.send();

  await expectDenied(f, "resource-exhausted", {
    data: {
      requestId: "22345678-1234-4123-8123-123456789abc",
      contactIds: ["contact1"],
    },
  });
});

test("multiple contacts linked to one account create one notification", async () => {
  const f = fixture();
  f.records.set("users/sender/trustedContacts/contact2", {
    linkedUserId: "recipient",
    emergencyContact: true,
    emergencyInAppOptIn: true,
  });

  const result = await f.send({
    data: {
      requestId: REQUEST_ID,
      contactIds: ["contact1", "contact2"],
    },
  });

  assert.equal(result.inAppRecordCount, 1);
});

test("one ineligible contact prevents partial creation", async () => {
  const f = fixture();

  await expectDenied(f, "failed-precondition", {
    data: {
      requestId: REQUEST_ID,
      contactIds: ["contact1", "missingContact"],
    },
  });
});

test("arbitrary destination fields are rejected", async () => {
  const f = fixture();

  await expectDenied(f, "invalid-argument", {
    data: {
      requestId: REQUEST_ID,
      contactIds: ["contact1"],
      recipientIds: ["arbitraryUser"],
    },
  });
});