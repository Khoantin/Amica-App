const test = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const vm = require("node:vm");

const EVENT_ID = "sender_12345678-1234-4123-8123-123456789abc";
const EVENT = `emergencyEvents/${EVENT_ID}`;
const TIMELINE = `${EVENT}/recipients/recipient`;
const LIMIT = `${EVENT}/responseLimits/recipient`;

class HttpsError extends Error {
  constructor(code, message) { super(message); this.code = code; }
}

function fixture() {
  let clock = 0;
  const records = new Map([
    [EVENT, {ownerId: "sender", recipientIds: ["recipient", "recipient2"], status: "active",
      triggerType: "emergency_button"}],
    ["users/recipient", {role: "user", accountStatus: "active"}],
    ["users/recipient2", {role: "user", accountStatus: "active"}],
    ["users/stranger", {role: "user", accountStatus: "active"}],
    [TIMELINE, {recipientUid: "recipient", deliveredAt: "t0", pushStatus: "sent", pushedAt: "t0",
      seenAt: null, response: null, respondedAt: null, updatedAt: "t0"}],
  ]);
  let writes = 0;
  const ref = (p) => ({path: p, collection: (name) => coll(`${p}/${name}`)});
  const coll = (p) => ({doc: (id) => ref(`${p}/${id}`)});
  const db = {
    collection: (name) => coll(name),
    async runTransaction(callback) {
      const pending = [];
      const result = await callback({
        async get(reference) {
          assert.equal(pending.length, 0, "reads before writes");
          const data = records.get(reference.path);
          return {exists: data !== undefined, get: (field) => data?.[field]};
        },
        update(reference, data) { pending.push([reference.path, data, true]); },
        set(reference, data, options) { pending.push([reference.path, data, options?.merge === true]); },
      });
      for (const [p, data, merge] of pending) {
        records.set(p, merge ? {...records.get(p), ...data} : data);
        writes++;
      }
      return result;
    },
  };
  const sandbox = {exports: {}, Buffer, require(name) {
    if (name === "firebase-functions/v2/https") return {onCall: (_, handler) => handler, HttpsError};
    // Each server timestamp is distinct so "latest wins" and "set once" are visible.
    if (name === "firebase-admin/firestore") return {getFirestore: () => db,
      FieldValue: {serverTimestamp: () => `t${++clock}`, delete: () => undefined}};
    if (name === "firebase-functions/logger") return {error() {}};
    throw new Error(name);
  }};
  vm.runInNewContext(fs.readFileSync(path.join(__dirname, "emergencyResponses.js"), "utf8"), sandbox);
  return {
    records, writes: () => writes,
    respond: (response, uid = "recipient", data = {eventId: EVENT_ID, response}) =>
      sandbox.exports.respondToEmergencyAlert({auth: uid ? {uid} : null, data})
        .then((r) => JSON.parse(JSON.stringify(r))),
  };
}
const timeline = (f) => f.records.get(TIMELINE);
async function denied(f, code, ...args) {
  const before = JSON.stringify([...f.records]);
  await assert.rejects(() => f.respond(...args), (error) => error.code === code);
  assert.equal(JSON.stringify([...f.records]), before, "nothing written");
}

// ---------------- seen ----------------

test("seen records seenAt and nothing else", async () => {
  const f = fixture();
  assert.deepEqual(await f.respond("seen"), {cancelled: false});
  assert.equal(timeline(f).seenAt, "t1");
  assert.equal(timeline(f).response, null);
  assert.equal(timeline(f).respondedAt, null);
  assert.equal(timeline(f).deliveredAt, "t0", "delivery fields are kept");
});

test("seen is idempotent and never overwrites an earlier seenAt", async () => {
  const f = fixture(); await f.respond("seen");
  const after = JSON.stringify(timeline(f));
  assert.deepEqual(await f.respond("seen"), {cancelled: false});
  assert.equal(JSON.stringify(timeline(f)), after);
});

// ---------------- responses ----------------

for (const response of ["calling", "on_my_way", "cant_help"]) {
  test(`${response} sets the response and seenAt when missing`, async () => {
    const f = fixture(); await f.respond(response);
    assert.equal(timeline(f).response, response);
    assert.equal(timeline(f).respondedAt, "t1");
    assert.equal(timeline(f).seenAt, "t1");
    assert.equal(timeline(f).updatedAt, "t1");
  });
}

test("the latest response wins and seenAt keeps its first value", async () => {
  const f = fixture();
  await f.respond("seen");
  await f.respond("on_my_way");
  await f.respond("cant_help");
  assert.equal(timeline(f).response, "cant_help");
  assert.equal(timeline(f).seenAt, "t1");
  assert.notEqual(timeline(f).respondedAt, "t1");
});

test("seen after a response keeps the response", async () => {
  const f = fixture(); await f.respond("calling"); await f.respond("seen");
  assert.equal(timeline(f).response, "calling");
});

test("a response only touches the caller's own timeline doc", async () => {
  const f = fixture(); await f.respond("on_my_way", "recipient2");
  assert.equal(f.records.get(`${EVENT}/recipients/recipient2`).response, "on_my_way");
  assert.equal(f.records.get(`${EVENT}/recipients/recipient2`).recipientUid, "recipient2");
  assert.equal(timeline(f).response, null);
});

test("an event made before the timeline existed gets the doc created", async () => {
  const f = fixture(); f.records.delete(TIMELINE);
  await f.respond("calling");
  assert.equal(timeline(f).recipientUid, "recipient");
  assert.equal(timeline(f).response, "calling");
});

// ---------------- who may respond ----------------

test("a non-recipient gets not-found and writes nothing", async () => denied(fixture(), "not-found", "seen", "stranger"));
test("the sender is not a recipient", async () => denied(fixture(), "not-found", "seen", "sender"));
test("a missing event gets the same not-found", async () =>
  denied(fixture(), "not-found", "seen", "recipient", {eventId: "missing", response: "seen"}));
test("an inactive recipient is refused", async () => {
  const f = fixture(); f.records.get("users/recipient").accountStatus = "suspended";
  await denied(f, "permission-denied", "seen");
});
test("a recipient without a profile is refused", async () => {
  const f = fixture(); f.records.delete("users/recipient");
  await denied(f, "permission-denied", "seen");
});
test("signed-out caller is refused", async () => denied(fixture(), "unauthenticated", "seen", null));

for (const [label, data] of [
  ["unknown response", {eventId: EVENT_ID, response: "help"}],
  ["missing response", {eventId: EVENT_ID}],
  ["path in event id", {eventId: "a/b", response: "seen"}],
  ["extra field", {eventId: EVENT_ID, response: "seen", recipientUid: "recipient2"}],
]) {
  test(`${label} is rejected`, async () => denied(fixture(), "invalid-argument", "seen", "recipient", data));
}

// ---------------- event state ----------------

test("after cancel it returns cancelled and writes nothing", async () => {
  const f = fixture(); f.records.get(EVENT).status = "cancelled";
  const before = JSON.stringify([...f.records]);
  assert.deepEqual(await f.respond("on_my_way"), {cancelled: true});
  assert.equal(JSON.stringify([...f.records]), before);
  assert.equal(f.records.has(LIMIT), false, "a cancelled reply doesn't count");
});

test("an event in another state is refused", async () => {
  const f = fixture(); f.records.get(EVENT).status = "resolved";
  await denied(f, "failed-precondition", "seen");
});

// ---------------- rate limit ----------------

test("the 31st response to one event is refused", async () => {
  const f = fixture();
  for (let i = 0; i < 30; i++) await f.respond(i % 2 ? "calling" : "seen");
  assert.equal(f.records.get(LIMIT).count, 30);
  const before = JSON.stringify(timeline(f));
  await assert.rejects(() => f.respond("cant_help"), (error) => error.code === "resource-exhausted");
  assert.equal(JSON.stringify(timeline(f)), before);
});

test("the limit is per recipient", async () => {
  const f = fixture();
  for (let i = 0; i < 30; i++) await f.respond("seen");
  assert.deepEqual(await f.respond("calling", "recipient2"), {cancelled: false});
});

// ---------------- reminders ----------------

for (const [response, stops] of [["calling", true], ["on_my_way", true], ["seen", false], ["cant_help", false]]) {
  test(`${response} ${stops ? "removes" : "keeps"} nextReminderAt`, async () => {
    const f = fixture(); f.records.get(EVENT).nextReminderAt = "soon";
    await f.respond(response);
    assert.equal(f.records.get(EVENT).nextReminderAt, stops ? undefined : "soon");
    assert.equal(f.records.get(EVENT).status, "active");
  });
}
test("an alert without reminders isn't written to", async () => {
  const f = fixture(); const before = JSON.stringify(f.records.get(EVENT));
  await f.respond("calling"); assert.equal(JSON.stringify(f.records.get(EVENT)), before);
  assert.equal(f.writes(), 2, "the rate limit and the recipient's own timeline");
});
