const test = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const vm = require("node:vm");
const REQUEST_ID = "12345678-1234-4123-8123-123456789abc";
const EVENT_PATH = `emergencyEvents/sender_${REQUEST_ID}`;
const NOTIFICATION_PATH = `users/recipient/emergencyNotifications/sender_${REQUEST_ID}`;
class HttpsError extends Error {
  constructor(code, message, details) { super(message); this.code = code; this.details = details; }
}
// Fake FCM: records every multicast; tokens listed in `dead` come back unregistered.
function fakeMessaging({dead = [], throws = false} = {}) {
  const sent = [];
  return {sent, async sendEachForMulticast(message) {
    sent.push(JSON.parse(JSON.stringify(message)));
    if (throws) throw Object.assign(new Error("FCM unavailable"), {code: "messaging/internal-error"});
    const responses = message.tokens.map((token) => dead.includes(token) ?
      {success: false, error: {code: "messaging/registration-token-not-registered",
        message: `Requested entity was not found for ${token}.`}} : {success: true});
    return {successCount: responses.filter((r) => r.success).length, responses};
  }};
}
function fixture({push = {}} = {}) {
  const messaging = fakeMessaging(push);
  const logs = [];
  const records = new Map([
    ["users/sender", {accountStatus: "active"}],
    ["users/sender/emergencySettings/preset", {message: "TEST: Please check on me.", receiveInApp: false}],
    ["users/sender/trustedContacts/contact1", {linkedUserId: "recipient", emergencyContact: true, emergencyInAppOptIn: true}],
    ["users/recipient", {role: "user", accountStatus: "active"}],
    ["users/recipient/emergencySettings/preset", {message: "My preset", receiveInApp: true}],
  ]);
  function reference(documentPath) {
    return {path: documentPath, collection: (name) => collectionRef(`${documentPath}/${name}`),
      async get() {
        const value = records.get(documentPath);
        return {exists: records.has(documentPath), get: (field) => value?.[field]};
      },
      async update(value) {
        assert.ok(records.has(documentPath), "update of a missing document");
        records.set(documentPath, {...records.get(documentPath), ...value});
      },
      async delete() { records.delete(documentPath); }};
  }
  function collectionRef(collectionPath) {
    return {doc: (id) => reference(`${collectionPath}/${id}`), async get() {
      const docs = [...records.keys()]
        .filter((key) => key.startsWith(`${collectionPath}/`) && !key.slice(collectionPath.length + 1).includes("/"))
        .map((key) => ({ref: reference(key), get: (field) => records.get(key)[field]}));
      return {docs};
    }};
  }
  const db = {
    collection: (name) => collectionRef(name),
    async runTransaction(callback) {
      const pending = [];
      const transaction = {
        async get(ref) {
          assert.equal(pending.length, 0, "Firestore requires reads before writes");
          const value = records.get(ref.path);
          return {exists: records.has(ref.path), data: () => value, get: (field) => value?.[field]};
        },
        create(ref, value) { pending.push({kind: "create", path: ref.path, value}); },
        set(ref, value) { pending.push({kind: "set", path: ref.path, value}); },
      };
      const result = await callback(transaction);
      for (const write of pending) {
        if (write.kind === "create" && records.has(write.path)) throw new Error("Document already exists.");
      }
      for (const write of pending) records.set(write.path, write.value);
      return result;
    },
  };
  function load(file) {
    const sandbox = {exports: {}, module: {}, Buffer, require(name) {
      if (name === "firebase-functions/v2/https") return {onCall: (_options, handler) => handler, HttpsError};
      if (name === "firebase-admin/firestore") return {getFirestore: () => db,
        Timestamp: {fromMillis: (millis) => ({toMillis: () => millis})},
        FieldValue: {serverTimestamp: () => ({toMillis: () => Date.now()})}};
      if (name === "firebase-admin/messaging") return {getMessaging: () => messaging};
      if (name === "firebase-functions/logger") return {error() {},
        warn: (text, fields) => logs.push(JSON.parse(JSON.stringify({text, fields})))};
      if (name === "./emergencyPush") return load("emergencyPush.js");
      if (name === "./emergencyEvents") return load("emergencyEvents.js");
      if (name === "./mail") return load("mail.js");
      throw new Error(`Unexpected import: ${name}`);
    }};
    sandbox.module.exports = sandbox.exports;
    vm.runInNewContext(fs.readFileSync(path.join(__dirname, file), "utf8"), sandbox, {filename: file});
    return sandbox.module.exports;
  }
  const sandbox = {exports: load("emergencyAlerts.js")};
  return {records, messaging, logs, loadPush: () => load("emergencyPush.js"), send: (overrides = {}) => sandbox.exports.sendEmergencyInAppAlert({
    auth: {uid: "sender"}, data: {requestId: REQUEST_ID, contactIds: ["contact1"]}, ...overrides,
  })};
}
const location = () => ({latitude: 53.5461, longitude: -113.4938, accuracyMeters: 25, capturedAtMillis: Date.now() - 1000});
const dataWith = (snapshot) => ({data: {requestId: REQUEST_ID, contactIds: ["contact1"], location: snapshot}});
async function expectDenied(f, code, overrides = {}) {
  const before = [...f.records.entries()];
  await assert.rejects(() => f.send(overrides), (error) => error.code === code);
  assert.deepEqual([...f.records.entries()], before);
}

test("valid no-location request creates an event and private notification", async () => {
  const f = fixture(); const result = await f.send();
  assert.equal(result.inAppRecordCount, 1); assert.equal(result.duplicate, false);
  const event = f.records.get(EVENT_PATH); const notice = f.records.get(NOTIFICATION_PATH);
  assert.equal(event.ownerId, "sender"); assert.equal(event.triggerType, "emergency_button");
  assert.equal(event.message, "TEST: Please check on me."); assert.equal(notice.read, false);
  assert.equal(notice.senderUid, "sender"); assert.equal(notice.message, event.message);
  assert.equal(Object.hasOwn(event, "location"), false); assert.equal(Object.hasOwn(notice, "location"), false);
});
const withTrigger = (trigger, extra = {}) => ({data: {requestId: REQUEST_ID, contactIds: ["contact1"], trigger, ...extra}});
for (const trigger of ["emergency_button", "cover_gesture", "voice_duress", "duress_passcode"]) {
  test(`trigger ${trigger} is stored on the event, and the inbox record keeps its type`, async () => {
    const f = fixture(); await f.send(withTrigger(trigger));
    assert.equal(f.records.get(EVENT_PATH).triggerType, trigger);
    assert.equal(f.records.get(NOTIFICATION_PATH).type, "emergency_button");
  });
}
test("a null trigger means the button", async () => { const f = fixture(); await f.send(withTrigger(null)); assert.equal(f.records.get(EVENT_PATH).triggerType, "emergency_button"); });
for (const trigger of ["", "other", "check_in_timer", "COVER_GESTURE", 1, true, {}, ["cover_gesture"]]) {
  test(`trigger ${JSON.stringify(trigger)} is rejected without writes`, async () => expectDenied(fixture(), "invalid-argument", withTrigger(trigger)));
}
test("retrying with the same trigger is a duplicate", async () => {
  const f = fixture(); await f.send(withTrigger("cover_gesture"));
  assert.equal((await f.send(withTrigger("cover_gesture"))).duplicate, true);
});
test("a retry can't change the trigger", async () => {
  const f = fixture(); await f.send(withTrigger("cover_gesture"));
  await expectDenied(f, "failed-precondition", withTrigger("voice_duress"));
  await expectDenied(f, "failed-precondition");
});
test("a hidden trigger shares the 30-second limit", async () => {
  const f = fixture(); await f.send();
  await expectDenied(f, "resource-exhausted", withTrigger("cover_gesture", {requestId: "22345678-1234-4123-8123-123456789abc"}));
});
test("signed-out sender denied", async () => expectDenied(fixture(), "unauthenticated", {auth: null}));
test("inactive sender denied", async () => { const f = fixture(); f.records.set("users/sender", {accountStatus: "inactive"}); await expectDenied(f, "permission-denied"); });
test("contact outside sender list denied", async () => expectDenied(fixture(), "failed-precondition", {data: {requestId: REQUEST_ID, contactIds: ["someoneElse"]}}));
test("emergency designation required", async () => { const f = fixture(); f.records.get("users/sender/trustedContacts/contact1").emergencyContact = false; await expectDenied(f, "failed-precondition"); });
test("sender in-app opt-in required", async () => { const f = fixture(); f.records.get("users/sender/trustedContacts/contact1").emergencyInAppOptIn = false; await expectDenied(f, "failed-precondition"); });
test("recipient receiving opt-in required", async () => { const f = fixture(); f.records.get("users/recipient/emergencySettings/preset").receiveInApp = false; await expectDenied(f, "failed-precondition"); });
test("inactive recipient denied", async () => { const f = fixture(); f.records.set("users/recipient", {accountStatus: "inactive"}); await expectDenied(f, "failed-precondition"); });
test("blank message denied", async () => { const f = fixture(); f.records.get("users/sender/emergencySettings/preset").message = " "; await expectDenied(f, "failed-precondition"); });
test("same request retry creates no extra records", async () => {
  const f = fixture(); await f.send(); const before = [...f.records.entries()];
  assert.equal((await f.send()).duplicate, true); assert.deepEqual([...f.records.entries()], before);
});
test("different contacts with same ID denied", async () => { const f = fixture(); await f.send(); await expectDenied(f, "failed-precondition", {data: {requestId: REQUEST_ID, contactIds: ["differentContact"]}}); });
test("new alert during cooldown denied", async () => { const f = fixture(); await f.send(); await expectDenied(f, "resource-exhausted", {data: {requestId: "22345678-1234-4123-8123-123456789abc", contactIds: ["contact1"]}}); });
test("multiple contacts linked to one recipient deduplicated", async () => {
  const f = fixture(); f.records.set("users/sender/trustedContacts/contact2", {linkedUserId: "recipient", emergencyContact: true, emergencyInAppOptIn: true});
  assert.equal((await f.send({data: {requestId: REQUEST_ID, contactIds: ["contact1", "contact2"]}})).inAppRecordCount, 1);
});
test("ineligible contact prevents partial creation", async () => expectDenied(fixture(), "failed-precondition", {data: {requestId: REQUEST_ID, contactIds: ["contact1", "missing"]}}));
test("arbitrary destination rejected", async () => expectDenied(fixture(), "invalid-argument", {data: {requestId: REQUEST_ID, contactIds: ["contact1"], recipientIds: ["arbitrary"]}}));

test("location is attached identically to event and private notification", async () => {
  const f = fixture(); const snapshot = location(); await f.send(dataWith(snapshot));
  assert.equal(JSON.stringify(f.records.get(EVENT_PATH).location), JSON.stringify(snapshot));
  assert.equal(JSON.stringify(f.records.get(NOTIFICATION_PATH).location), JSON.stringify(snapshot));
  assert.equal(f.records.has(`users/sender/emergencyNotifications/sender_${REQUEST_ID}`), false);
});
test("zero coordinates and zero accuracy are valid", async () => {
  const f = fixture(); await f.send(dataWith({...location(), latitude: 0, longitude: 0, accuracyMeters: 0}));
  assert.equal(f.records.get(EVENT_PATH).location.latitude, 0);
});
test("reordered location properties still retry idempotently", async () => {
  const f = fixture(); const loc = location(); await f.send(dataWith(loc)); const before = [...f.records.entries()];
  const reordered = {capturedAtMillis: loc.capturedAtMillis, accuracyMeters: loc.accuracyMeters, longitude: loc.longitude, latitude: loc.latitude};
  assert.equal((await f.send(dataWith(reordered))).duplicate, true);
  assert.deepEqual([...f.records.entries()], before);
});
test("changed coordinates cannot overwrite an existing alert", async () => {
  const f = fixture(); const loc = location(); await f.send(dataWith(loc));
  await expectDenied(f, "failed-precondition", dataWith({...loc, latitude: 54}));
});
test("changed capture time cannot overwrite an existing alert", async () => {
  const f = fixture(); const loc = location(); await f.send(dataWith(loc));
  await expectDenied(f, "failed-precondition", dataWith({...loc, capturedAtMillis: loc.capturedAtMillis - 1000}));
});
test("location cannot be removed on retry", async () => { const f = fixture(); await f.send(dataWith(location())); await expectDenied(f, "failed-precondition"); });
test("location cannot be added to legacy no-location alert", async () => { const f = fixture(); await f.send(); await expectDenied(f, "failed-precondition", dataWith(location())); });
test("explicit null remains compatible with legacy alerts", async () => { const f = fixture(); await f.send(); assert.equal((await f.send(dataWith(null))).duplicate, true); });
test("an older pending snapshot retains original time rather than appearing current", async () => {
  const f = fixture(); const loc = {...location(), capturedAtMillis: Date.now() - 86400000};
  await f.send(dataWith(loc)); assert.equal(f.records.get(NOTIFICATION_PATH).location.capturedAtMillis, loc.capturedAtMillis);
});
test("location does not bypass recipient consent", async () => {
  const f = fixture(); f.records.get("users/recipient/emergencySettings/preset").receiveInApp = false;
  await expectDenied(f, "failed-precondition", dataWith(location()));
});
for (const [label, patch] of [
  ["latitude range", {latitude: 91}], ["longitude range", {longitude: -181}],
  ["NaN", {latitude: NaN}], ["infinity", {longitude: Infinity}],
  ["numeric string", {latitude: "53"}], ["negative accuracy", {accuracyMeters: -1}],
  ["unbounded accuracy", {accuracyMeters: 100001}], ["fractional timestamp", {capturedAtMillis: 1.5}],
  ["zero timestamp", {capturedAtMillis: 0}], ["future timestamp", {capturedAtMillis: Date.now() + 3600000}],
  ["unknown property", {recipientUid: "other"}],
]) {
  test(`rejects ${label} without writes`, async () => expectDenied(fixture(), "invalid-argument", dataWith({...location(), ...patch})));
}
test("missing location field rejected", async () => { const loc = location(); delete loc.accuracyMeters; await expectDenied(fixture(), "invalid-argument", dataWith(loc)); });
test("array location rejected", async () => expectDenied(fixture(), "invalid-argument", dataWith([53, -113])));

// ---------------------------------------------------------------
// Push notifications (best effort, after commit)
// ---------------------------------------------------------------

function withDevices(f, devices) {
  for (const [uid, tokens] of Object.entries(devices)) {
    tokens.forEach((token, i) => f.records.set(`users/${uid}/devices/device${i}`, {token, platform: "android"}));
  }
}
function addSecondRecipient(f) {
  f.records.set("users/sender/trustedContacts/contact2", {linkedUserId: "recipient2", emergencyContact: true, emergencyInAppOptIn: true});
  f.records.set("users/recipient2", {role: "support", accountStatus: "active"});
  f.records.set("users/recipient2/emergencySettings/preset", {message: "x", receiveInApp: true});
}
const twoContacts = {data: {requestId: REQUEST_ID, contactIds: ["contact1", "contact2"]}};

test("push goes to every device of every recipient with a type-only payload", async () => {
  const f = fixture(); addSecondRecipient(f);
  withDevices(f, {recipient: ["r1-a", "r1-b"], recipient2: ["r2-a"], sender: ["sender-token"]});
  await f.send(twoContacts);

  const tokens = f.messaging.sent.flatMap((m) => m.tokens).sort();
  assert.deepEqual(tokens, ["r1-a", "r1-b", "r2-a"], "sender's own devices are never pushed");
  for (const message of f.messaging.sent) {
    assert.deepEqual(Object.keys(message).sort(), ["android", "data", "tokens"]);
    assert.deepEqual(message.data, {type: "emergency_alert"});
    assert.deepEqual(message.android, {priority: "high"});
    const serialized = JSON.stringify(message);
    for (const secret of ["sender", REQUEST_ID, "Please check on me", "recipient"]) {
      assert.ok(!serialized.includes(secret), `payload leaked ${secret}`);
    }
  }
  for (const uid of ["recipient", "recipient2"]) {
    const notice = f.records.get(`users/${uid}/emergencyNotifications/sender_${REQUEST_ID}`);
    assert.equal(notice.pushStatus, "sent");
    assert.ok(notice.pushedAt);
  }
});

test("a recipient without devices is recorded as no_device", async () => {
  const f = fixture(); await f.send();
  assert.equal(f.messaging.sent.length, 0);
  assert.equal(f.records.get(NOTIFICATION_PATH).pushStatus, "no_device");
});

test("a duplicate retry doesn't push again", async () => {
  const f = fixture(); withDevices(f, {recipient: ["r1"]});
  await f.send(); assert.equal(f.messaging.sent.length, 1);
  assert.equal((await f.send()).duplicate, true);
  assert.equal(f.messaging.sent.length, 1);
});

test("a rejected alert sends no push", async () => {
  const f = fixture(); withDevices(f, {recipient: ["r1"]});
  f.records.get("users/recipient/emergencySettings/preset").receiveInApp = false;
  await assert.rejects(() => f.send(), (error) => error.code === "failed-precondition");
  assert.equal(f.messaging.sent.length, 0);
});

test("a push failure doesn't fail or change the alert", async () => {
  const f = fixture({push: {throws: true}}); withDevices(f, {recipient: ["r1"]});
  const result = await f.send();
  assert.deepEqual(JSON.parse(JSON.stringify(result)),
    {eventId: `sender_${REQUEST_ID}`, state: "active", inAppRecordCount: 1, duplicate: false});
  assert.equal(f.records.get(NOTIFICATION_PATH).pushStatus, "failed");
  assert.equal(f.records.get(EVENT_PATH).status, "active");
});

test("unregistered tokens are deleted and live ones kept", async () => {
  const f = fixture({push: {dead: ["stale"]}}); withDevices(f, {recipient: ["stale", "live"]});
  await f.send();
  assert.equal(f.records.has("users/recipient/devices/device0"), false);
  assert.equal(f.records.get("users/recipient/devices/device1").token, "live");
  assert.equal(f.records.get(NOTIFICATION_PATH).pushStatus, "sent");
});

test("rejected tokens log FCM's code and message only", async () => {
  const f = fixture({push: {dead: ["stale-token-xyz"]}}); withDevices(f, {recipient: ["stale-token-xyz", "live"]});
  await f.send();
  assert.deepEqual(f.logs, [{text: "Emergency push token rejected.", fields: {
    code: "messaging/registration-token-not-registered",
    message: "Requested entity was not found for [token].",
  }}]);
  const serialized = JSON.stringify(f.logs);
  for (const secret of ["stale-token-xyz", "live", "recipient", "sender", REQUEST_ID]) {
    assert.ok(!serialized.includes(secret), `log leaked ${secret}`);
  }
});

// The alert's own transaction already rejects inactive recipients, so these
// call pushToRecipients directly to cover a status change after the commit.
async function pushDirect(f, recipients) {
  const push = f.loadPush();
  await push.pushToRecipients({recipients, eventId: `sender_${REQUEST_ID}`,
    type: "emergency_alert", statusField: "pushStatus", timeField: "pushedAt"});
}
for (const [label, profile] of [
  ["suspended", {role: "user", accountStatus: "suspended"}],
  ["disabled", {role: "support", accountStatus: "disabled"}],
  ["unknown-role", {role: "legacy", accountStatus: "active"}],
  ["role-less", {accountStatus: "active"}],
  ["missing", null],
]) {
  test(`a ${label} recipient gets no push and is recorded as inactive`, async () => {
    const f = fixture(); withDevices(f, {recipient: ["r1"]});
    f.records.set(NOTIFICATION_PATH, {read: false});
    if (profile) f.records.set("users/recipient", profile); else f.records.delete("users/recipient");
    await pushDirect(f, ["recipient"]);
    assert.equal(f.messaging.sent.length, 0);
    assert.equal(f.records.get(NOTIFICATION_PATH).pushStatus, "inactive");
    assert.equal(f.records.get("users/recipient/devices/device0").token, "r1", "devices are left alone");
  });
}
test("an inactive recipient doesn't block pushes to active ones", async () => {
  const f = fixture(); addSecondRecipient(f); withDevices(f, {recipient: ["r1"], recipient2: ["r2"]});
  f.records.set(NOTIFICATION_PATH, {read: false});
  f.records.set(`users/recipient2/emergencyNotifications/sender_${REQUEST_ID}`, {read: false});
  f.records.get("users/recipient").accountStatus = "suspended";
  await pushDirect(f, ["recipient", "recipient2"]);
  assert.deepEqual(f.messaging.sent.flatMap((m) => m.tokens), ["r2"]);
  assert.equal(f.records.get(NOTIFICATION_PATH).pushStatus, "inactive");
  assert.equal(f.records.get(`users/recipient2/emergencyNotifications/sender_${REQUEST_ID}`).pushStatus, "sent");
});

test("all tokens unregistered is recorded as failed", async () => {
  const f = fixture({push: {dead: ["stale"]}}); withDevices(f, {recipient: ["stale"]});
  await f.send();
  assert.equal(f.records.get(NOTIFICATION_PATH).pushStatus, "failed");
  assert.equal(f.records.has("users/recipient/devices/device0"), false);
});

// ---------------------------------------------------------------
// E3a: delivery timeline, sender name, message override, reasons
// ---------------------------------------------------------------

const TIMELINE_PATH = `${EVENT_PATH}/recipients/recipient`;
const plain = (value) => JSON.parse(JSON.stringify(value));

test("a recipients timeline doc is created with the event", async () => {
  const f = fixture(); await f.send();
  const timeline = f.records.get(TIMELINE_PATH);
  assert.deepEqual(Object.keys(timeline).sort(), ["deliveredAt", "pushStatus", "pushedAt", "recipientUid",
    "respondedAt", "response", "seenAt", "updatedAt"]);
  assert.equal(timeline.recipientUid, "recipient");
  assert.ok(timeline.deliveredAt);
  assert.equal(timeline.seenAt, null); assert.equal(timeline.response, null); assert.equal(timeline.respondedAt, null);
  // No devices: the push outcome is mirrored onto the timeline.
  assert.equal(timeline.pushStatus, "no_device"); assert.ok(timeline.pushedAt);
});

test("each recipient gets their own timeline doc, with the push outcome", async () => {
  const f = fixture(); addSecondRecipient(f); withDevices(f, {recipient: ["r1"]});
  await f.send(twoContacts);
  assert.equal(f.records.get(TIMELINE_PATH).pushStatus, "sent");
  assert.equal(f.records.get(`${EVENT_PATH}/recipients/recipient2`).pushStatus, "no_device");
});

test("a rejected alert creates no timeline docs", async () => {
  const f = fixture(); f.records.get("users/recipient/emergencySettings/preset").receiveInApp = false;
  await assert.rejects(() => f.send(), (error) => error.code === "failed-precondition");
  assert.equal([...f.records.keys()].some((k) => k.includes("/recipients/")), false);
});

test("a timeline write failure doesn't fail the alert", async () => {
  const f = fixture(); withDevices(f, {recipient: ["r1"]});
  const realSet = f.records.set.bind(f.records);
  f.records.set = (key, value) => {
    if (key === TIMELINE_PATH && value.pushStatus) throw new Error("write failed");
    return realSet(key, value);
  };
  assert.equal((await f.send()).duplicate, false);
  assert.equal(f.records.get(NOTIFICATION_PATH).pushStatus, "sent");
});

test("the notification stores the sender's trimmed display name only", async () => {
  const f = fixture(); f.records.get("users/sender").displayName = "  Sam Rivera  ";
  f.records.get("users/sender").phoneNumber = "+17805550100";
  await f.send();
  const notice = f.records.get(NOTIFICATION_PATH);
  assert.equal(notice.senderName, "Sam Rivera");
  assert.ok(!JSON.stringify(notice).includes("+1780"));
});

test("a long sender name is cut to 80 characters without splitting an emoji", async () => {
  const f = fixture(); f.records.get("users/sender").displayName = "a".repeat(79) + "😀😀";
  await f.send();
  assert.equal(f.records.get(NOTIFICATION_PATH).senderName, "a".repeat(79) + "😀");
});

test("a missing display name is stored as an empty sender name", async () => {
  const f = fixture(); await f.send();
  assert.equal(f.records.get(NOTIFICATION_PATH).senderName, "");
});

const withMessage = (message, extra = {}) => ({data: {requestId: REQUEST_ID, contactIds: ["contact1"], message, ...extra}});

test("a message override is used for this alert only", async () => {
  const f = fixture(); await f.send(withMessage("  Call me now  "));
  assert.equal(f.records.get(EVENT_PATH).message, "Call me now");
  assert.equal(f.records.get(NOTIFICATION_PATH).message, "Call me now");
  assert.equal(f.records.get("users/sender/emergencySettings/preset").message, "TEST: Please check on me.");
});

test("an override works even without a saved message", async () => {
  const f = fixture(); f.records.get("users/sender/emergencySettings/preset").message = " ";
  assert.equal((await f.send(withMessage("Help"))).duplicate, false);
});

for (const [label, message] of [["blank", "   "], ["too long", "x".repeat(1001)], ["not text", 42]]) {
  test(`a ${label} message override is rejected without writes`, async () =>
    expectDenied(fixture(), "invalid-argument", withMessage(message)));
}

test("an explicit null message means the saved message", async () => {
  const f = fixture(); await f.send(withMessage(null));
  assert.equal(f.records.get(EVENT_PATH).message, "TEST: Please check on me.");
});

test("retrying with the same override is a duplicate", async () => {
  const f = fixture(); await f.send(withMessage("Call me"));
  assert.equal((await f.send(withMessage("Call me"))).duplicate, true);
});

test("a retry can't change or drop the override", async () => {
  const f = fixture(); await f.send(withMessage("Call me"));
  await expectDenied(f, "failed-precondition", withMessage("Something else"));
  await expectDenied(f, "failed-precondition");
});

test("a retry can't add an override to an alert sent with the saved message", async () => {
  const f = fixture(); await f.send();
  await expectDenied(f, "failed-precondition", withMessage("Call me"));
});

test("a retry still matches after the saved message changes", async () => {
  const f = fixture(); await f.send();
  f.records.get("users/sender/emergencySettings/preset").message = "New preset";
  assert.equal((await f.send()).duplicate, true);
});

async function expectReason(f, contactId, reason, overrides = {}) {
  const before = [...f.records.entries()];
  await assert.rejects(() => f.send(overrides), (error) => {
    assert.equal(error.code, "failed-precondition");
    assert.deepEqual(plain(error.details), {contactId, reason});
    return true;
  });
  assert.deepEqual([...f.records.entries()], before, "all or nothing");
}
const contact1 = (f) => f.records.get("users/sender/trustedContacts/contact1");

test("reason not_emergency_contact", async () => { const f = fixture(); contact1(f).emergencyContact = false; await expectReason(f, "contact1", "not_emergency_contact"); });
test("reason not_emergency_contact for a deleted contact", async () => expectReason(fixture(), "gone", "not_emergency_contact", {data: {requestId: REQUEST_ID, contactIds: ["gone"]}}));
test("reason in_app_off", async () => { const f = fixture(); contact1(f).emergencyInAppOptIn = false; await expectReason(f, "contact1", "in_app_off"); });
test("reason not_linked", async () => { const f = fixture(); delete contact1(f).linkedUserId; await expectReason(f, "contact1", "not_linked"); });
test("reason not_linked for a self-link", async () => { const f = fixture(); contact1(f).linkedUserId = "sender"; await expectReason(f, "contact1", "not_linked"); });
test("reason recipient_inactive", async () => { const f = fixture(); f.records.get("users/recipient").accountStatus = "suspended"; await expectReason(f, "contact1", "recipient_inactive"); });
test("reason recipient_inactive for a missing profile", async () => { const f = fixture(); f.records.delete("users/recipient"); await expectReason(f, "contact1", "recipient_inactive"); });
test("reason recipient_not_receiving", async () => { const f = fixture(); f.records.get("users/recipient/emergencySettings/preset").receiveInApp = false; await expectReason(f, "contact1", "recipient_not_receiving"); });

test("a recipient refusal names the contact the sender chose for them", async () => {
  const f = fixture(); addSecondRecipient(f);
  f.records.get("users/recipient2").accountStatus = "disabled";
  await expectReason(f, "contact2", "recipient_inactive", twoContacts);
});

test("the first ineligible contact is named, and nothing is created", async () => {
  const f = fixture(); addSecondRecipient(f);
  f.records.get("users/sender/trustedContacts/contact2").emergencyInAppOptIn = false;
  await expectReason(f, "contact2", "in_app_off", twoContacts);
});

// ---------------- duress passcode ----------------

const DURESS_LEAD = "Sent with a duress code. They may be with someone. Don't reply or call in a way " +
  "that could reveal this alert. Consider calling for help instead of calling them.";

test("a duress alert puts the duress lead before the saved message, in the event and the inbox", async () => {
  const f = fixture(); await f.send(withTrigger("duress_passcode"));
  const expected = `${DURESS_LEAD}\nTEST: Please check on me.`;
  assert.equal(f.records.get(EVENT_PATH).message, expected);
  assert.equal(f.records.get(NOTIFICATION_PATH).message, expected);
  assert.equal(f.records.get(EVENT_PATH).customMessage, false);
});

test("a duress message stays within 1000 characters without splitting an emoji", async () => {
  const f = fixture();
  f.records.get("users/sender/emergencySettings/preset").message = "x".repeat(990) + "\u{1F600}\u{1F600}";
  await f.send(withTrigger("duress_passcode"));
  const message = f.records.get(EVENT_PATH).message;
  assert.ok(message.length <= 1000);
  assert.ok(message.startsWith(`${DURESS_LEAD}\nxxx`));
  assert.ok(!/[\uD800-\uDBFF]$/.test(message), "ends in half an emoji");
});

test("a duress alert can't carry a message override", async () =>
  expectDenied(fixture(), "invalid-argument", withTrigger("duress_passcode", {message: "Call me"})));

test("a duress retry is a duplicate", async () => {
  const f = fixture(); await f.send(withTrigger("duress_passcode"));
  assert.equal((await f.send(withTrigger("duress_passcode"))).duplicate, true);
});

test("a duress alert shares the 30-second limit", async () => {
  const f = fixture(); await f.send(withTrigger("cover_gesture"));
  await expectDenied(f, "resource-exhausted", {data: {requestId: "22345678-1234-4123-8123-123456789abc",
    contactIds: ["contact1"], trigger: "duress_passcode"}});
});

test("a duress alert's push is the same type-only payload, with nothing about duress", async () => {
  const f = fixture(); withDevices(f, {recipient: ["r1-a"]});
  await f.send(withTrigger("duress_passcode"));
  assert.equal(f.messaging.sent.length, 1);
  assert.deepEqual(f.messaging.sent[0].data, {type: "emergency_alert"});
  assert.ok(!JSON.stringify(f.messaging.sent[0]).toLowerCase().includes("duress"));
});

// ---------------------------------------------------------------
// Email alerts
// ---------------------------------------------------------------
const VERIFIED = {uid: "sender", token: {email_verified: true}};
function withEmailContact(f, id = "mail1", fields = {}) {
  f.records.set(`users/sender/trustedContacts/${id}`, {name: "Kim", email: "kim@example.com",
    emergencyContact: true, emergencyEmailOptIn: true, ...fields});
  return f;
}
const emailOnly = (extra = {}) => ({auth: VERIFIED, data: {requestId: REQUEST_ID, emailContactIds: ["mail1"], ...extra}});
const mails = (f) => [...f.records.entries()].filter(([key]) => key.startsWith("mail/"));

test("an email-only alert queues one email and no in-app records", async () => {
  const f = withEmailContact(fixture());
  f.records.get("users/sender").displayName = "Sam";
  const result = await f.send(emailOnly({location: location()}));
  assert.equal(result.inAppRecordCount, 0); assert.equal(result.emailCount, 1);
  const event = f.records.get(EVENT_PATH);
  assert.deepEqual(JSON.parse(JSON.stringify(event.recipientIds)), []);
  assert.deepEqual(JSON.parse(JSON.stringify(event.emailContactIds)), ["mail1"]);
  assert.equal(Object.hasOwn(event, "emailAddresses"), false, "addresses stay off the event recipients can read");
  const [[id, mail]] = mails(f);
  assert.equal(id, `mail/sender_${REQUEST_ID}_alert_0`);
  assert.equal(mail.to, "kim@example.com");
  assert.equal(mail.message.subject, "Please check on Sam");
  assert.match(mail.message.text, /^TEST: Please check on me\.\nLocation: https:\/\/maps\.google\.com\/\?q=53\.546100,-113\.493800 \(accuracy ~25 m\)$/);
  assert.equal(f.records.get(`emailAlerts/sender_${REQUEST_ID}`).ownerId, "sender");
  assert.equal(f.records.get("emailLimits/sender").count, 1);
  assert.equal(f.messaging.sent.length, 0);
});

test("in-app and email together: both go, and the response says how many emails", async () => {
  const f = withEmailContact(fixture());
  const result = await f.send({auth: VERIFIED, data: {requestId: REQUEST_ID, contactIds: ["contact1"], emailContactIds: ["mail1"]}});
  assert.equal(result.inAppRecordCount, 1); assert.equal(result.emailCount, 1);
  assert.equal(mails(f).length, 1);
});

test("a contact with email off is refused, and nothing is written", async () => {
  const f = withEmailContact(fixture(), "mail1", {emergencyEmailOptIn: false});
  await assert.rejects(() => f.send(emailOnly()), (error) => error.code === "failed-precondition" &&
    error.details.reason === "email_off" && error.details.contactId === "mail1");
  assert.equal(f.records.has(EVENT_PATH), false); assert.equal(mails(f).length, 0);
});

test("a contact without a valid address is refused", async () => {
  const f = withEmailContact(fixture(), "mail1", {email: "not-an-address"});
  await expectDenied(f, "failed-precondition", emailOnly());
});

test("a contact that isn't an emergency contact can't be emailed", async () => {
  const f = withEmailContact(fixture(), "mail1", {emergencyContact: false});
  await expectDenied(f, "failed-precondition", emailOnly());
});

test("an unverified sender can't send email alerts", async () => {
  const f = withEmailContact(fixture());
  await assert.rejects(() => f.send({...emailOnly(), auth: {uid: "sender"}}),
    (error) => error.code === "failed-precondition" && error.details.reason === "email_unverified");
  assert.equal(f.records.has(EVENT_PATH), false);
});

test("a retry of the same alert sends no second email", async () => {
  const f = withEmailContact(fixture());
  await f.send(emailOnly());
  const before = JSON.stringify([...f.records]);
  assert.equal((await f.send(emailOnly())).duplicate, true);
  assert.equal(JSON.stringify([...f.records]), before);
  assert.equal(mails(f).length, 1);
});

test("a retry can't add or drop email contacts", async () => {
  const f = withEmailContact(withEmailContact(fixture()), "mail2", {email: "lee@example.com"});
  await f.send(emailOnly());
  await expectDenied(f, "failed-precondition", emailOnly({emailContactIds: ["mail1", "mail2"]}));
});

test("two contacts with the same address get one email", async () => {
  const f = withEmailContact(withEmailContact(fixture()), "mail2", {email: "KIM@example.com"});
  assert.equal((await f.send(emailOnly({emailContactIds: ["mail1", "mail2"]}))).emailCount, 1);
});

test("a duress alert is emailed like any other, with the duress lead first", async () => {
  const f = withEmailContact(fixture());
  await f.send(emailOnly({trigger: "duress_passcode"}));
  const [[, mail]] = mails(f);
  assert.match(mail.message.text, /^Sent with a duress code\. They may be with someone\./);
  assert.match(mail.message.text, /TEST: Please check on me\.$/);
  assert.doesNotMatch(mail.message.subject, /duress/i);
});

test("daily cap: an email-only alert past the limit is refused, so the app can text instead", async () => {
  const f = withEmailContact(fixture());
  f.records.set("emailLimits/sender", {day: new Date().toISOString().slice(0, 10), count: 20});
  await assert.rejects(() => f.send(emailOnly()),
    (error) => error.code === "resource-exhausted" && error.details.reason === "email_limit");
  assert.equal(f.records.has(EVENT_PATH), false);
});

test("daily cap: an in-app alert still goes when the email limit is reached", async () => {
  const f = withEmailContact(fixture());
  f.records.set("emailLimits/sender", {day: new Date().toISOString().slice(0, 10), count: 20});
  const result = await f.send({auth: VERIFIED, data: {requestId: REQUEST_ID, contactIds: ["contact1"], emailContactIds: ["mail1"]}});
  assert.equal(result.inAppRecordCount, 1); assert.equal(result.emailCount, 0);
  assert.equal(mails(f).length, 0);
});

test("daily cap: only the emails left today are sent, and yesterday's count doesn't matter", async () => {
  const f = withEmailContact(withEmailContact(fixture()), "mail2", {email: "lee@example.com"});
  f.records.set("emailLimits/sender", {day: new Date().toISOString().slice(0, 10), count: 19});
  assert.equal((await f.send(emailOnly({emailContactIds: ["mail1", "mail2"]}))).emailCount, 1);
  assert.equal(f.records.get("emailLimits/sender").count, 20);

  const g = withEmailContact(fixture());
  g.records.set("emailLimits/sender", {day: "2000-01-01", count: 20});
  assert.equal((await g.send(emailOnly())).emailCount, 1);
  assert.equal(g.records.get("emailLimits/sender").count, 1);
});

test("no email contacts: nothing about email changes", async () => {
  const f = fixture(); const result = await f.send({auth: VERIFIED, data: {requestId: REQUEST_ID, contactIds: ["contact1"]}});
  assert.equal("emailCount" in result, false);
  assert.equal(Object.hasOwn(f.records.get(EVENT_PATH), "emailContactIds"), false);
  assert.equal(mails(f).length, 0); assert.equal(f.records.has("emailLimits/sender"), false);
});

test("no contacts at all is still refused", async () => expectDenied(fixture(), "invalid-argument",
  {auth: VERIFIED, data: {requestId: REQUEST_ID, contactIds: [], emailContactIds: []}}));
