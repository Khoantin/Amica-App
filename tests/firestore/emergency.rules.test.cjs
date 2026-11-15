const {test, before, beforeEach, after} = require("node:test");
const fs = require("node:fs");
const path = require("node:path");

const {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails,
} = require("@firebase/rules-unit-testing");

const {
  doc,
  getDoc,
  setDoc,
  updateDoc,
  deleteDoc,
  serverTimestamp,
  Timestamp,
} = require("firebase/firestore");

let env;

const eventPath = "emergencyEvents/button-test";
const voicePath = "emergencyEvents/voice-test";
const noticePath =
  "users/recipient/emergencyNotifications/button-test";

function database(uid) {
  return uid
    ? env.authenticatedContext(uid).firestore()
    : env.unauthenticatedContext().firestore();
}

function reference(uid, documentPath) {
  return doc(database(uid), documentPath);
}

function cancel(uid, documentPath) {
  return updateDoc(reference(uid, documentPath), {
    status: "cancelled",
    updatedAt: serverTimestamp(),
  });
}

before(async () => {
  if (process.env.FIRESTORE_EMULATOR_HOST !== "127.0.0.1:8085") {
    throw new Error("Run through the configured Firestore emulator.");
  }

  env = await initializeTestEnvironment({
    projectId: "demo-deals-rules",
    firestore: {
      host: "127.0.0.1",
      port: 8085,
      rules: fs.readFileSync(
        path.resolve(__dirname, "../../firestore.rules"),
        "utf8"
      ),
    },
  });
});

beforeEach(async () => {
  await env.clearFirestore();

  await env.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    const timestamp = Timestamp.fromMillis(1000);

    const event = {
      ownerId: "sender",
      recipientIds: ["recipient"],
      triggerType: "emergency_button",
      status: "active",
      message: "TEST ONLY",
      startedAt: timestamp,
      updatedAt: timestamp,
    };

    await setDoc(doc(db, eventPath), event);

    await setDoc(doc(db, voicePath), {
      ownerId: "sender",
      recipientIds: ["recipient"],
      triggerType: "voice_duress",
      status: "active",
      startedAt: timestamp,
      updatedAt: timestamp,
    });

    await setDoc(doc(db, noticePath), {
      eventId: "button-test",
      senderUid: "sender",
      type: "emergency_button",
      message: "TEST ONLY",
      createdAt: timestamp,
      read: false,
    });
  });
});

after(async () => {
  if (env) await env.cleanup();
});

test("sender can read their event", async () => {
  await assertSucceeds(getDoc(reference("sender", eventPath)));
});

test("recipient can read their event", async () => {
  await assertSucceeds(getDoc(reference("recipient", eventPath)));
});

test("unrelated user cannot read the event", async () => {
  await assertFails(getDoc(reference("stranger", eventPath)));
});

test("signed-out user cannot read the event", async () => {
  await assertFails(getDoc(reference(null, eventPath)));
});

test("sender cannot directly cancel a button alert", async () => {
  await assertFails(cancel("sender", eventPath));
});

test("recipient cannot cancel the event", async () => {
  await assertFails(cancel("recipient", eventPath));
});

test("sender can still cancel a voice-duress event", async () => {
  await assertSucceeds(cancel("sender", voicePath));
});

test("recipient cannot cancel a voice-duress event", async () => {
  await assertFails(cancel("recipient", voicePath));
});

test("sender cannot change event recipients", async () => {
  await assertFails(updateDoc(reference("sender", eventPath), {
    recipientIds: ["stranger"],
  }));
});

test("sender cannot delete an event", async () => {
  await assertFails(deleteDoc(reference("sender", eventPath)));
});

test("client cannot create a button alert", async () => {
  await assertFails(setDoc(
    reference("sender", "emergencyEvents/forged"),
    {
      ownerId: "sender",
      recipientIds: ["recipient"],
      triggerType: "emergency_button",
      status: "active",
      startedAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    }
  ));
});

test("recipient can read their notification", async () => {
  await assertSucceeds(getDoc(reference("recipient", noticePath)));
});

test("sender cannot read the recipient's private inbox", async () => {
  await assertFails(getDoc(reference("sender", noticePath)));
});

test("unrelated user cannot read the notification", async () => {
  await assertFails(getDoc(reference("stranger", noticePath)));
});

test("signed-out user cannot read the notification", async () => {
  await assertFails(getDoc(reference(null, noticePath)));
});

test("recipient can mark a notification read", async () => {
  await assertSucceeds(updateDoc(reference("recipient", noticePath), {
    read: true,
  }));
});

test("recipient cannot rewrite the notification message", async () => {
  await assertFails(updateDoc(reference("recipient", noticePath), {
    message: "Changed",
    read: true,
  }));
});

test("recipient cannot mark a notification cancelled", async () => {
  await assertFails(updateDoc(reference("recipient", noticePath), {
    status: "cancelled",
  }));
});

test("recipient cannot create a notification", async () => {
  await assertFails(setDoc(
    reference("recipient", "users/recipient/emergencyNotifications/forged"),
    {message: "Forged", read: false}
  ));
});

test("recipient cannot delete a notification", async () => {
  await assertFails(deleteDoc(reference("recipient", noticePath)));
});