const test = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const vm = require("node:vm");
const EVENT_ID = "sender_12345678-1234-4123-8123-123456789abc";
const EVENT = `emergencyEvents/${EVENT_ID}`;
const NOTICE = `users/recipient/emergencyNotifications/${EVENT_ID}`;
class HttpsError extends Error {
  constructor(code, message) { super(message); this.code = code; }
}
function fixture({throwsPush = false} = {}) {
  const sent = [];
  const messaging = {async sendEachForMulticast(message) {
    sent.push(JSON.parse(JSON.stringify(message)));
    if (throwsPush) throw new Error("FCM unavailable");
    return {successCount: message.tokens.length, responses: message.tokens.map(() => ({success: true}))};
  }};
  const records = new Map([
    [EVENT, {ownerId: "sender", recipientIds: ["recipient"], triggerType: "emergency_button",
      status: "active", message: "TEST", location: {latitude: 53, longitude: -113}, startedAt: "original"}],
    [NOTICE, {eventId: EVENT_ID, senderUid: "sender", type: "emergency_button", message: "TEST",
      read: true, createdAt: "original", location: {latitude: 53, longitude: -113}}],
    ["users/recipient", {role: "user", accountStatus: "active"}],
  ]);
  let writes = 0;
  function ref(p) {
    return {path: p, collection: (name) => coll(`${p}/${name}`),
      async get() { const data = records.get(p); return {exists: !!data, get: (key) => data?.[key]}; },
      async update(data) { assert.ok(records.has(p)); records.set(p, {...records.get(p), ...data}); },
      async delete() { records.delete(p); }};
  }
  function coll(p) {
    return {doc: (id) => ref(`${p}/${id}`), async get() {
      return {docs: [...records.keys()].filter((k) => k.startsWith(`${p}/`) && !k.slice(p.length + 1).includes("/"))
        .map((k) => ({ref: ref(k), get: (f) => records.get(k)[f]}))};
    }};
  }
  const db = {
    collection: (name) => coll(name),
    async runTransaction(callback) {
      const pending = [];
      const result = await callback({
        async get(reference) {
          assert.equal(pending.length, 0, "All reads must precede writes");
          const data = records.get(reference.path);
          return {exists: !!data, get: (key) => data?.[key]};
        },
        update(reference, data) { pending.push([reference.path, data]); },
        create(reference, data) { pending.push([reference.path, data, "create"]); },
      });
      for (const [p, , kind] of pending) assert.equal(records.has(p), kind !== "create");
      for (const [p, data] of pending) { records.set(p, {...records.get(p), ...data}); writes++; }
      return result;
    },
  };
  function load(file) {
    const sandbox = {exports: {}, module: {}, Buffer, require(name) {
      if (name === "firebase-functions/v2/https") return {onCall: (_, handler) => handler, HttpsError};
      if (name === "firebase-admin/firestore") return {getFirestore: () => db, FieldValue: {serverTimestamp: () => "cancel-time"},
        Timestamp: {fromMillis: (millis) => ({toMillis: () => millis})}};
      if (name === "firebase-admin/messaging") return {getMessaging: () => messaging};
      if (name === "firebase-functions/logger") return {error() {}, warn() {}};
      if (name === "./emergencyPush") return load("emergencyPush.js");
      if (name === "./mail") return load("mail.js");
      throw new Error(name);
    }};
    sandbox.module.exports = sandbox.exports;
    vm.runInNewContext(fs.readFileSync(path.join(__dirname, file), "utf8"), sandbox);
    return sandbox.module.exports;
  }
  const sandbox = {exports: load("emergencyCancellation.js")};
  return {records, sent, writes: () => writes, cancel: (overrides = {}) => sandbox.exports.cancelEmergencyInAppAlert({
    auth: {uid: "sender"}, data: {eventId: EVENT_ID}, ...overrides,
  })};
}
async function denied(f, code, overrides) {
  const before = JSON.stringify([...f.records]);
  await assert.rejects(() => f.cancel(overrides), (error) => error.code === code);
  assert.equal(JSON.stringify([...f.records]), before);
  assert.equal(f.writes(), 0);
}
test("owner cancellation updates event and notification, preserving content and read state", async () => {
  const f = fixture(); const result = await f.cancel();
  assert.equal(result.state, "cancelled"); assert.equal(result.alreadyCancelled, false);
  assert.equal(result.inAppRecordCount, 1);
  for (const p of [EVENT, NOTICE]) {
    assert.equal(f.records.get(p).status, "cancelled");
    assert.equal(f.records.get(p).message, "TEST");
    assert.deepEqual(f.records.get(p).location, {latitude: 53, longitude: -113});
    assert.equal(f.records.get(p).cancelledAt, "cancel-time");
  }
  assert.equal(f.records.get(NOTICE).read, true);
  assert.equal(f.records.get(NOTICE).createdAt, "original");
  assert.equal(f.records.get(EVENT).startedAt, "original");
});
test("repeated cancellation is idempotent and does not write again", async () => {
  const f = fixture(); await f.cancel(); const writes = f.writes(); const before = JSON.stringify([...f.records]);
  assert.equal((await f.cancel()).alreadyCancelled, true);
  assert.equal(f.writes(), writes); assert.equal(JSON.stringify([...f.records]), before);
});
test("signed-out caller denied", async () => denied(fixture(), "unauthenticated", {auth: null}));
test("recipient cannot cancel sender's event", async () => denied(fixture(), "permission-denied", {auth: {uid: "recipient"}}));
test("unrelated account cannot cancel", async () => denied(fixture(), "permission-denied", {auth: {uid: "stranger"}}));
test("missing event denied without revealing existence", async () => denied(fixture(), "permission-denied", {data: {eventId: "missing"}}));
test("arbitrary owner and recipients in payload rejected", async () => denied(fixture(), "invalid-argument", {data: {eventId: EVENT_ID, ownerId: "sender", recipientIds: ["stranger"]}}));
test("path traversal rejected", async () => denied(fixture(), "invalid-argument", {data: {eventId: "a/b"}}));
test("voice duress events written by older apps not modified", async () => { const f = fixture(); f.records.get(EVENT).triggerType = "voice_duress"; await denied(f, "failed-precondition"); });
for (const trigger of ["cover_gesture", "voice_duress", "check_in_timer", "duress_passcode"]) {
  test(`function-created ${trigger} event is cancelled`, async () => {
    const f = fixture(); Object.assign(f.records.get(EVENT), {triggerType: trigger, selectedContactIds: ["contact1"]});
    assert.equal((await f.cancel()).state, "cancelled");
    assert.equal(f.records.get(EVENT).status, "cancelled"); assert.equal(f.records.get(NOTICE).status, "cancelled");
  });
}
test("unknown trigger not modified", async () => { const f = fixture(); Object.assign(f.records.get(EVENT), {triggerType: "other", selectedContactIds: ["contact1"]}); await denied(f, "failed-precondition"); });
test("unsupported event state rejected", async () => { const f = fixture(); f.records.get(EVENT).status = "resolved"; await denied(f, "failed-precondition"); });
test("missing notification prevents partial cancellation", async () => { const f = fixture(); f.records.delete(NOTICE); await denied(f, "failed-precondition"); });
test("notification belonging to another sender prevents writes", async () => { const f = fixture(); f.records.get(NOTICE).senderUid = "other"; await denied(f, "failed-precondition"); });
test("all original recipients are updated", async () => {
  const f = fixture(); const second = `users/recipient2/emergencyNotifications/${EVENT_ID}`;
  f.records.get(EVENT).recipientIds.push("recipient2"); f.records.set(second, {...f.records.get(NOTICE), read: false});
  assert.equal((await f.cancel()).inAppRecordCount, 2);
  assert.equal(f.records.get(second).status, "cancelled"); assert.equal(f.records.get(second).read, false);
});
test("legacy cancelled event repairs notifications without changing its cancellation timestamp", async () => {
  const f = fixture(); f.records.get(EVENT).status = "cancelled"; f.records.get(EVENT).cancelledAt = "earlier";
  assert.equal((await f.cancel()).alreadyCancelled, true);
  assert.equal(f.records.get(NOTICE).status, "cancelled"); assert.equal(f.records.get(NOTICE).cancelledAt, "earlier");
});
test("invalid recipient list prevents writes", async () => { const f = fixture(); f.records.get(EVENT).recipientIds = ["recipient", "recipient"]; await denied(f, "failed-precondition"); });
test("cancellation works without current contact or receiving-preference records", async () => {
  const f = fixture(); assert.equal(f.records.has("users/sender/trustedContacts/contact1"), false);
  assert.equal((await f.cancel()).state, "cancelled");
});
// ---------------------------------------------------------------
// Push notifications (best effort, after commit)
// ---------------------------------------------------------------

test("cancellation pushes the cancelled type to every recipient device", async () => {
  const f = fixture();
  f.records.set("users/recipient/devices/d1", {token: "r1", platform: "android"});
  f.records.set("users/sender/devices/d1", {token: "sender-token", platform: "android"});
  await f.cancel();
  assert.equal(f.sent.length, 1);
  assert.deepEqual(f.sent[0].tokens, ["r1"]);
  assert.deepEqual(f.sent[0].data, {type: "emergency_cancelled"});
  assert.ok(!JSON.stringify(f.sent[0]).includes(EVENT_ID));
  assert.equal(f.records.get(NOTICE).cancelPushStatus, "sent");
  assert.equal(f.records.get(NOTICE).cancelPushedAt, "cancel-time");
});

test("repeating a cancellation doesn't push again", async () => {
  const f = fixture(); f.records.set("users/recipient/devices/d1", {token: "r1", platform: "android"});
  await f.cancel(); await f.cancel();
  assert.equal(f.sent.length, 1);
});

test("a push failure doesn't fail the cancellation", async () => {
  const f = fixture({throwsPush: true}); f.records.set("users/recipient/devices/d1", {token: "r1", platform: "android"});
  assert.equal((await f.cancel()).state, "cancelled");
  assert.equal(f.records.get(EVENT).status, "cancelled");
  assert.equal(f.records.get(NOTICE).cancelPushStatus, "failed");
});

test("a recipient suspended since the alert gets no cancellation push", async () => {
  const f = fixture(); f.records.set("users/recipient/devices/d1", {token: "r1", platform: "android"});
  f.records.get("users/recipient").accountStatus = "suspended";
  assert.equal((await f.cancel()).state, "cancelled");
  assert.equal(f.sent.length, 0);
  assert.equal(f.records.get(NOTICE).cancelPushStatus, "inactive");
});

test("cancellation keeps the recipients timeline docs unchanged", async () => {
  const f = fixture();
  const timelinePath = `${EVENT}/recipients/recipient`;
  const timeline = {recipientUid: "recipient", deliveredAt: "t0", pushStatus: "sent", pushedAt: "t0",
    seenAt: "t1", response: "on_my_way", respondedAt: "t1", updatedAt: "t1"};
  f.records.set(timelinePath, {...timeline});
  await f.cancel();
  assert.deepEqual(f.records.get(timelinePath), timeline);
});

test("a denied cancellation sends no push", async () => {
  const f = fixture(); f.records.set("users/recipient/devices/d1", {token: "r1", platform: "android"});
  await assert.rejects(() => f.cancel({auth: {uid: "intruder"}}), (error) => error.code === "permission-denied");
  assert.equal(f.sent.length, 0);
});

// ---------------------------------------------------------------
// "I'm okay now" emails
// ---------------------------------------------------------------
const okayMails = (f) => [...f.records.entries()].filter(([key]) => key.startsWith(`mail/${EVENT_ID}_okay_`));
function withEmails(f, {emailOnly = false} = {}) {
  f.records.set(`emailAlerts/${EVENT_ID}`, {ownerId: "sender", to: ["kim@example.com", "lee@example.com"], senderName: "Sam"});
  if (emailOnly) {
    f.records.set(EVENT, {...f.records.get(EVENT), recipientIds: []});
    f.records.delete(NOTICE);
  }
  return f;
}

test("cancelling an emailed alert sends each address one okay email", async () => {
  const f = withEmails(fixture());
  const result = await f.cancel();
  assert.equal(result.okayEmailCount, 2);
  const sent = okayMails(f);
  assert.deepEqual(sent.map(([, mail]) => mail.to), ["kim@example.com", "lee@example.com"]);
  assert.equal(sent[0][1].message.subject, "Update from Sam");
  assert.equal(sent[0][1].message.text, "Update: I'm okay now. You can ignore my last message.");
});

test("cancelling again sends no more okay emails", async () => {
  const f = withEmails(fixture());
  await f.cancel();
  const result = await f.cancel();
  assert.equal(result.alreadyCancelled, true); assert.equal(result.okayEmailCount, 0);
  assert.equal(okayMails(f).length, 2);
});

test("an email-only alert (no in-app recipients) can be cancelled", async () => {
  const f = withEmails(fixture(), {emailOnly: true});
  const result = await f.cancel();
  assert.equal(result.state, "cancelled"); assert.equal(result.inAppRecordCount, 0);
  assert.equal(okayMails(f).length, 2);
});

test("without emails, an event with no recipients still can't be cancelled here", async () => {
  const f = fixture();
  f.records.set(EVENT, {...f.records.get(EVENT), recipientIds: []});
  await denied(f, "failed-precondition");
});

test("another owner's emailAlerts record doesn't relax the recipient check", async () => {
  const f = withEmails(fixture(), {emailOnly: true});
  f.records.set(`emailAlerts/${EVENT_ID}`, {...f.records.get(`emailAlerts/${EVENT_ID}`), ownerId: "someoneElse"});
  await denied(f, "failed-precondition");
});

test("cancelling an alert that sent no emails sends none", async () => {
  const f = fixture(); assert.equal((await f.cancel()).okayEmailCount, 0);
  assert.equal(okayMails(f).length, 0);
});
