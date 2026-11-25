const test = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const vm = require("node:vm");

const ID = "12345678-1234-4123-8123-123456789abc";
const OTHER_ID = "22345678-1234-4123-8123-123456789abc";
const TIMER = "checkInTimers/sender";
const EVENT = `emergencyEvents/sender_${ID}`;
const NOTICE = `users/recipient/emergencyNotifications/sender_${ID}`;
const MINUTE = 60_000;
const HOUR = 60 * MINUTE;
const START = 1_800_000_000_000;

class HttpsError extends Error {
  constructor(code, message, details) { super(message); this.code = code; this.details = details; }
}
const timestamp = (millis) => ({toMillis: () => millis});
// Objects from the vm come from another realm, and timestamps become numbers.
const plain = (value) => JSON.parse(JSON.stringify(value, (_key, v) =>
  v && typeof v.toMillis === "function" ? v.toMillis() : v));

function fixture() {
  const clock = {now: START};
  const sent = [];
  const logs = [];
  const hooks = {beforeHandling: null, push: null, failOn: null};
  const records = new Map([
    ["users/sender", {role: "user", accountStatus: "active", displayName: "Sam"}],
    ["users/sender/devices/phone", {token: "owner-token"}],
    ["users/sender/emergencySettings/preset", {message: "Please check on me.", receiveInApp: false}],
    ["users/sender/trustedContacts/contact1", {name: "Robin", linkedUserId: "recipient",
      emergencyContact: true, emergencyInAppOptIn: true}],
    ["users/recipient", {role: "user", accountStatus: "active"}],
    ["users/recipient/devices/phone", {token: "recipient-token"}],
    ["users/recipient/emergencySettings/preset", {message: "Mine", receiveInApp: true}],
  ]);

  function snapshot(key) {
    const value = records.get(key);
    return {id: key.split("/").pop(), ref: reference(key), exists: value !== undefined,
      data: () => (value ? {...value} : undefined), get: (field) => value?.[field]};
  }
  function children(prefix) {
    return [...records.keys()].filter((key) =>
      key.startsWith(`${prefix}/`) && !key.slice(prefix.length + 1).includes("/"));
  }
  function query(prefix, filters = [], max = Infinity) {
    const read = () => {
      const docs = children(prefix).map(snapshot).filter((doc) => filters.every(({field, op, value}) => {
        const actual = doc.get(field);
        if (op === "==") return actual === value;
        if (op === "<=") return actual !== undefined && actual.toMillis() <= value.toMillis();
        throw new Error(`Unexpected operator ${op}`);
      }));
      return {docs: docs.slice(0, max), size: Math.min(docs.length, max)};
    };
    return {
      read,
      where: (field, op, value) => query(prefix, [...filters, {field, op, value}], max),
      orderBy: () => query(prefix, filters, max),
      limit: (n) => query(prefix, filters, n),
      async get() {
        const result = read();
        if (prefix === "checkInTimers" && hooks.beforeHandling) await hooks.beforeHandling();
        return result;
      },
    };
  }
  function reference(key) {
    return {id: key.split("/").pop(), path: key, read: () => snapshot(key),
      collection: (name) => collection(`${key}/${name}`),
      async get() { return snapshot(key); },
      async update(value) {
        assert.ok(records.has(key), `update of a missing document: ${key}`);
        records.set(key, {...records.get(key), ...value});
      },
      async delete() { records.delete(key); }};
  }
  function collection(prefix) {
    return {doc: (id) => reference(`${prefix}/${id}`), ...query(prefix)};
  }
  // Transactions run one at a time, like Firestore deciding a conflict.
  let queue = Promise.resolve();
  const db = {
    collection,
    runTransaction(callback) {
      const result = queue.then(async () => {
        const pending = [];
        const transaction = {
          async get(target) {
            assert.equal(pending.length, 0, "Firestore requires reads before writes");
            if (hooks.failOn && target.path === hooks.failOn) throw Object.assign(new Error("boom"), {code: "unavailable"});
            return target.read();
          },
          create(ref, value) { pending.push({kind: "create", key: ref.path, value}); },
          set(ref, value) { pending.push({kind: "set", key: ref.path, value}); },
          update(ref, value) { pending.push({kind: "update", key: ref.path, value}); },
          delete(ref) { pending.push({kind: "delete", key: ref.path}); },
        };
        const value = await callback(transaction);
        for (const write of pending) {
          if (write.kind === "create") assert.ok(!records.has(write.key), `${write.key} already exists`);
          if (write.kind === "update") assert.ok(records.has(write.key));
        }
        for (const write of pending) {
          if (write.kind === "delete") records.delete(write.key);
          else if (write.kind === "update") records.set(write.key, {...records.get(write.key), ...write.value});
          else records.set(write.key, write.value);
        }
        return value;
      });
      queue = result.catch(() => {});
      return result;
    },
  };
  const messaging = {async sendEachForMulticast(message) {
    sent.push(plain(message));
    if (hooks.push) hooks.push(message);
    return {successCount: message.tokens.length, responses: message.tokens.map(() => ({success: true}))};
  }};
  class FakeDate extends Date { static now() { return clock.now; } }
  const modules = {};
  function load(file) {
    if (modules[file]) return modules[file];
    const sandbox = {exports: {}, module: {}, Buffer, Date: FakeDate, require(name) {
      if (name === "firebase-functions/v2/https") return {onCall: (_options, handler) => handler, HttpsError};
      if (name === "firebase-functions/v2/scheduler") {
        return {onSchedule: (scheduleOptions, handler) => Object.assign(handler, {scheduleOptions})};
      }
      if (name === "firebase-admin/firestore") {
        return {getFirestore: () => db, Timestamp: {fromMillis: timestamp},
          FieldValue: {serverTimestamp: () => timestamp(clock.now)}};
      }
      if (name === "firebase-admin/messaging") return {getMessaging: () => messaging};
      if (name === "firebase-functions/logger") {
        const log = (text, fields) => logs.push(plain({text, fields: fields ?? null}));
        return {error: log, warn: log, info: log};
      }
      if (name.startsWith("./")) return load(`${name.slice(2)}.js`);
      throw new Error(`Unexpected import: ${name}`);
    }};
    sandbox.module.exports = sandbox.exports;
    vm.runInNewContext(fs.readFileSync(path.join(__dirname, file), "utf8"), sandbox, {filename: file});
    modules[file] = sandbox.module.exports;
    return modules[file];
  }
  const api = load("checkInTimer.js");
  const call = (name) => async (data, auth = {uid: "sender"}) => plain(await api[name]({auth, data}));
  return {
    clock, sent, logs, hooks, records, api, load,
    timer: () => plain(records.get(TIMER) ?? null),
    start: (data = {}, auth) => call("startCheckInTimer")({timerId: ID, durationMinutes: 30, ...data}, auth),
    checkIn: (data = {}, auth) => call("confirmCheckIn")({timerId: ID, ...data}, auth),
    extend: (data, auth) => call("extendCheckInTimer")({timerId: ID, ...data}, auth),
    sweep: () => api.sweepCheckInTimers(),
  };
}
const location = (extra = {}) => ({latitude: 53.5461, longitude: -113.4938, accuracyMeters: 25,
  capturedAtMillis: START - 1000, ...extra});
async function denied(f, code, promise, reason) {
  const before = plain([...f.records.entries()]);
  await assert.rejects(promise, (error) => error.code === code &&
    (reason === undefined || error.details?.reason === reason));
  assert.deepEqual(plain([...f.records.entries()]), before, "nothing was written");
}

// ---------------- start ----------------

test("start saves the timer and returns its times", async () => {
  const f = fixture();
  const result = await f.start({note: "  walking home  ", location: location()});
  assert.deepEqual(result, {timerId: ID, state: "active", endsAtMillis: START + 30 * MINUTE,
    fireAtMillis: START + 32 * MINUTE, serverNowMillis: START, eventId: null, reachableContacts: 1, duplicate: false});
  assert.deepEqual(f.timer(), {timerId: ID, state: "active", startedAt: START, endsAt: START + 30 * MINUTE,
    nextActionAt: START + 25 * MINUTE, updatedAt: START, note: "walking home", location: location()});
});
test("the note and location are optional", async () => {
  const f = fixture(); await f.start({note: "   ", location: null});
  assert.equal("note" in f.timer(), false); assert.equal("location" in f.timer(), false);
});
test("the first action is the next reminder still to come", async () => {
  const short = fixture(); await short.start({durationMinutes: 2});
  assert.equal(short.timer().nextActionAt, START + 2 * MINUTE, "too short for the 5-minute reminder");
  const ten = fixture(); await ten.start({durationMinutes: 10});
  assert.equal(ten.timer().nextActionAt, START + 5 * MINUTE);
});
for (const durationMinutes of [10, 15, 60, 720, 2]) {
  test(`${durationMinutes} minutes is accepted`, async () => { const f = fixture(); assert.equal((await f.start({durationMinutes})).state, "active"); });
}
for (const durationMinutes of [0, 1, 3, 9, 721, 10.5, -10, "30", null, undefined, NaN]) {
  test(`${String(durationMinutes)} minutes is refused`, async () => { const f = fixture(); await denied(f, "invalid-argument", f.start({durationMinutes})); });
}
for (const [name, data] of Object.entries({
  "a bad timer id": {timerId: "nope"}, "a numeric timer id": {timerId: 5}, "a long note": {note: "x".repeat(201)},
  "a non-text note": {note: 5}, "a bad location": {location: {latitude: 1}}, "an unknown field": {uid: "someone"},
  "a location from the future": {location: location({capturedAtMillis: START + 2 * MINUTE})},
})) {
  test(`start refuses ${name}`, async () => { const f = fixture(); await denied(f, "invalid-argument", f.start(data)); });
}
test("a 200-character note is accepted", async () => { const f = fixture(); await f.start({note: "x".repeat(200)}); assert.equal(f.timer().note.length, 200); });
test("start needs a signed-in, active account", async () => {
  const f = fixture();
  await denied(f, "unauthenticated", f.start({}, null));
  for (const accountStatus of ["suspended", "disabled", "inactive", undefined]) {
    f.records.set("users/sender", {role: "user", accountStatus});
    await denied(f, "permission-denied", f.start());
  }
  f.records.delete("users/sender");
  await denied(f, "permission-denied", f.start());
});
for (const [name, change] of Object.entries({
  "not an emergency contact": (r) => r.set("users/sender/trustedContacts/contact1", {linkedUserId: "recipient", emergencyContact: false, emergencyInAppOptIn: true}),
  "in-app off (text only)": (r) => r.set("users/sender/trustedContacts/contact1", {linkedUserId: "recipient", emergencyContact: true, emergencyInAppOptIn: false, emergencySmsRecipient: true}),
  "not linked": (r) => r.set("users/sender/trustedContacts/contact1", {emergencyContact: true, emergencyInAppOptIn: true}),
  "linked to the owner": (r) => r.set("users/sender/trustedContacts/contact1", {linkedUserId: "sender", emergencyContact: true, emergencyInAppOptIn: true}),
  "recipient suspended": (r) => r.set("users/recipient", {role: "user", accountStatus: "suspended"}),
  "recipient not receiving": (r) => r.set("users/recipient/emergencySettings/preset", {receiveInApp: false}),
  "no contacts": (r) => r.delete("users/sender/trustedContacts/contact1"),
})) {
  test(`start is refused when the only contact is: ${name}`, async () => {
    const f = fixture(); change(f.records);
    await denied(f, "failed-precondition", f.start(), "no_in_app_contact");
  });
}
test("starting again with the same id returns the same timer", async () => {
  const f = fixture(); await f.start(); f.clock.now += MINUTE;
  const again = await f.start({durationMinutes: 60});
  assert.equal(again.duplicate, true); assert.equal(again.endsAtMillis, START + 30 * MINUTE);
});
test("a second timer is refused while one is running", async () => {
  const f = fixture(); await f.start();
  await denied(f, "failed-precondition", f.start({timerId: OTHER_ID}), "already_active");
});
test("a new timer can start after a check-in", async () => {
  const f = fixture(); await f.start(); await f.checkIn();
  assert.equal((await f.start({timerId: OTHER_ID})).duplicate, false);
});
test("start can't reuse another alert's id", async () => {
  const f = fixture(); f.records.set(EVENT, {ownerId: "sender", status: "active"});
  await denied(f, "invalid-argument", f.start());
});

// ---------------- check in ----------------

test("a check-in ends the timer and strips the note and location", async () => {
  const f = fixture(); await f.start({note: "walking home", location: location()}); f.clock.now += MINUTE;
  assert.equal((await f.checkIn()).state, "checked_in");
  assert.deepEqual(f.timer(), {timerId: ID, state: "checked_in", startedAt: START, endsAt: START + 30 * MINUTE,
    nextActionAt: START + MINUTE + 24 * HOUR, updatedAt: START + MINUTE});
});
test("repeating a check-in changes nothing", async () => {
  const f = fixture(); await f.start(); await f.checkIn(); const before = f.timer(); f.clock.now += MINUTE;
  assert.equal((await f.checkIn()).state, "checked_in"); assert.deepEqual(f.timer(), before);
});
test("a check-in past the grace period counts if the alert hasn't gone out", async () => {
  const f = fixture(); await f.start(); f.clock.now += 33 * MINUTE;
  assert.equal((await f.checkIn()).state, "checked_in");
});
test("check-in refuses other timers, other users and bad input", async () => {
  const f = fixture(); await f.start();
  await denied(f, "not-found", f.checkIn({timerId: OTHER_ID}));
  f.records.set("users/other", {role: "user", accountStatus: "active"});
  await denied(f, "not-found", f.checkIn({}, {uid: "other"}));
  await denied(f, "unauthenticated", f.checkIn({}, null));
  await denied(f, "invalid-argument", f.checkIn({extra: 1}));
  f.records.set("users/sender", {role: "user", accountStatus: "suspended"});
  await denied(f, "permission-denied", f.checkIn());
});

// ---------------- extend ----------------

const ENDS = START + 30 * MINUTE;
test("extending moves the end and the reminder", async () => {
  const f = fixture(); await f.start({note: "n"}); f.clock.now += 27 * MINUTE;
  const result = await f.extend({expectedEndsAtMillis: ENDS, addMinutes: 15});
  assert.equal(result.endsAtMillis, ENDS + 15 * MINUTE); assert.equal(result.duplicate, false);
  assert.equal(f.timer().nextActionAt, ENDS + 10 * MINUTE); assert.equal(f.timer().note, "n");
});
test("retrying an extension doesn't add the time twice", async () => {
  const f = fixture(); await f.start(); const add = {expectedEndsAtMillis: ENDS, addMinutes: 30};
  await f.extend(add);
  const again = await f.extend(add);
  assert.equal(again.duplicate, true); assert.equal(again.endsAtMillis, ENDS + 30 * MINUTE);
});
test("extending twice on purpose adds both", async () => {
  const f = fixture(); await f.start(); await f.extend({expectedEndsAtMillis: ENDS, addMinutes: 15});
  const result = await f.extend({expectedEndsAtMillis: ENDS + 15 * MINUTE, addMinutes: 15});
  assert.equal(result.endsAtMillis, ENDS + 30 * MINUTE);
});
test("extending in the grace period counts from now", async () => {
  const f = fixture(); await f.start(); f.clock.now += 31 * MINUTE;
  const result = await f.extend({expectedEndsAtMillis: ENDS, addMinutes: 15});
  assert.equal(result.endsAtMillis, START + 46 * MINUTE);
  assert.equal((await f.extend({expectedEndsAtMillis: ENDS, addMinutes: 15})).duplicate, true);
});
test("an outdated end time is refused", async () => {
  const f = fixture(); await f.start();
  await denied(f, "failed-precondition", f.extend({expectedEndsAtMillis: ENDS - 1, addMinutes: 15}), "changed");
});
test("no timer can have more than 12 hours left", async () => {
  const f = fixture(); await f.start({durationMinutes: 720});
  await denied(f, "failed-precondition", f.extend({expectedEndsAtMillis: START + 12 * HOUR, addMinutes: 15}), "too_long");
  f.clock.now += 15 * MINUTE;
  assert.equal((await f.extend({expectedEndsAtMillis: START + 12 * HOUR, addMinutes: 15})).state, "active");
});
test("an ended timer isn't extended", async () => {
  const f = fixture(); await f.start(); await f.checkIn(); const before = f.timer();
  assert.equal((await f.extend({expectedEndsAtMillis: ENDS, addMinutes: 15})).state, "checked_in");
  assert.deepEqual(f.timer(), before);
});
test("extend refuses bad input, other timers and suspended accounts", async () => {
  const f = fixture(); await f.start();
  for (const addMinutes of [0, 10, 14, 61, -15, "15", null, undefined]) {
    await denied(f, "invalid-argument", f.extend({expectedEndsAtMillis: ENDS, addMinutes}));
  }
  await denied(f, "invalid-argument", f.extend({expectedEndsAtMillis: "soon", addMinutes: 15}));
  await denied(f, "not-found", f.extend({timerId: OTHER_ID, expectedEndsAtMillis: ENDS, addMinutes: 15}));
  await denied(f, "unauthenticated", f.extend({expectedEndsAtMillis: ENDS, addMinutes: 15}, null));
  f.records.set("users/sender", {role: "user", accountStatus: "disabled"});
  await denied(f, "permission-denied", f.extend({expectedEndsAtMillis: ENDS, addMinutes: 15}));
});

// ---------------- privacy ----------------

test("an unexpected failure is reported without details", async () => {
  const f = fixture(); f.hooks.failOn = "users/sender";
  await denied(f, "internal", f.start({note: "secret note", location: location()}));
  const text = JSON.stringify(f.logs);
  for (const secret of ["secret note", "53.5461", "sender"]) assert.ok(!text.includes(secret), secret);
});
