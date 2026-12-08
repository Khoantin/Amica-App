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
        if (op === "<=") return actual != null && actual.toMillis() <= value.toMillis();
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
        if (prefix === "locationShares" && hooks.beforeShares) await hooks.beforeShares();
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
      if (name === "node:crypto") return require("node:crypto");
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

// ---------------- sweep: reminders ----------------

const reminder = {tokens: ["owner-token"], data: {type: "check_in_reminder"}, android: {priority: "high"}};
const alertPush = {tokens: ["recipient-token"], data: {type: "emergency_alert"}, android: {priority: "high"}};
async function sweepAt(f, minutes) { f.clock.now = START + minutes * MINUTE; await f.sweep(); }

test("the sweep runs every minute on one instance", () => {
  const f = fixture(); const {schedule, maxInstances} = f.api.sweepCheckInTimers.scheduleOptions;
  assert.equal(schedule, "* * * * *"); assert.equal(maxInstances, 1);
});
test("each reminder is sent once, and nothing fires before the grace period ends", async () => {
  const f = fixture(); await f.start();
  await sweepAt(f, 24); assert.deepEqual(f.sent, []);
  await sweepAt(f, 25); await sweepAt(f, 26); assert.deepEqual(f.sent, [reminder]);
  await sweepAt(f, 30); await sweepAt(f, 31); assert.deepEqual(f.sent, [reminder, reminder]);
  f.clock.now = START + 32 * MINUTE - 1; await f.sweep();
  assert.equal(f.timer().state, "active"); assert.equal(f.records.has(EVENT), false);
});
test("a 2-minute test timer gets only the final reminder", async () => {
  const f = fixture(); await f.start({durationMinutes: 2});
  await sweepAt(f, 1); assert.deepEqual(f.sent, []);
  await sweepAt(f, 2); assert.deepEqual(f.sent, [reminder]);
  await sweepAt(f, 4); assert.equal(f.timer().state, "fired");
});
test("an extended timer is reminded again", async () => {
  const f = fixture(); await f.start(); await sweepAt(f, 25);
  await f.extend({expectedEndsAtMillis: ENDS, addMinutes: 15});
  await sweepAt(f, 30); assert.equal(f.sent.length, 1);
  await sweepAt(f, 40); assert.equal(f.sent.length, 2);
});
test("a suspended owner gets no reminder", async () => {
  const f = fixture(); await f.start(); f.records.set("users/sender", {role: "user", accountStatus: "suspended"});
  await sweepAt(f, 25); assert.deepEqual(f.sent, []);
});

// ---------------- sweep: firing ----------------

test("an overdue timer becomes an ordinary alert", async () => {
  const f = fixture(); await f.start({note: "walking home", location: location()}); await sweepAt(f, 32);
  const at = START + 32 * MINUTE;
  const message = "I set a check-in timer and didn't check in as planned. Note: walking home\nPlease check on me.";
  assert.deepEqual(plain(f.records.get(EVENT)), {ownerId: "sender", recipientIds: ["recipient"],
    selectedContactIds: ["contact1"], triggerType: "check_in_timer", status: "active", message, customMessage: true,
    startedAt: at, updatedAt: at, location: location(), nextReminderAt: at + 5 * MINUTE});
  assert.deepEqual(plain(f.records.get(NOTICE)), {eventId: `sender_${ID}`, senderUid: "sender", senderName: "Sam",
    type: "emergency_button", message, createdAt: at, read: false, location: location(), pushStatus: "sent", pushedAt: at});
  assert.equal(f.records.get(`${EVENT}/recipients/recipient`).pushStatus, "sent");
  assert.deepEqual(f.sent, [alertPush], "data-only push with just the type");
});
test("firing strips the note and location from the timer", async () => {
  const f = fixture(); await f.start({note: "walking home", location: location()}); await sweepAt(f, 32);
  assert.deepEqual(f.timer(), {timerId: ID, state: "fired", startedAt: START, endsAt: ENDS,
    nextActionAt: START + 32 * MINUTE + 24 * HOUR, updatedAt: START + 32 * MINUTE, eventId: `sender_${ID}`});
});
test("it fires once, however often the sweep runs", async () => {
  const f = fixture(); await f.start();
  for (const minute of [32, 33, 34, 60]) await sweepAt(f, minute);
  assert.equal(f.sent.filter((p) => p.data.type === "emergency_alert").length, 1);
});
test("two sweeps at once fire once", async () => {
  const f = fixture(); await f.start(); f.clock.now = START + 32 * MINUTE;
  await Promise.all([f.sweep(), f.sweep(), f.sweep()]);
  assert.equal(f.sent.filter((p) => p.data.type === "emergency_alert").length, 1);
  assert.equal([...f.records.keys()].filter((k) => k.startsWith("emergencyEvents/") && k.split("/").length === 2).length, 1);
});
test("a check-in just before the sweep stops it", async () => {
  const f = fixture(); await f.start(); f.clock.now = START + 32 * MINUTE; await f.checkIn(); await f.sweep();
  assert.equal(f.records.has(EVENT), false); assert.deepEqual(f.sent, []);
});
test("a check-in between the sweep's query and its transaction stops it", async () => {
  const f = fixture(); await f.start(); f.clock.now = START + 32 * MINUTE;
  f.hooks.beforeHandling = async () => { f.hooks.beforeHandling = null; await f.checkIn(); };
  await f.sweep();
  assert.equal(f.timer().state, "checked_in"); assert.equal(f.records.has(EVENT), false);
});
test("an extension between the query and the transaction stops it", async () => {
  const f = fixture(); await f.start(); f.clock.now = START + 32 * MINUTE;
  f.hooks.beforeHandling = async () => {
    f.hooks.beforeHandling = null; await f.extend({expectedEndsAtMillis: ENDS, addMinutes: 15});
  };
  await f.sweep();
  assert.equal(f.timer().state, "active"); assert.equal(f.records.has(EVENT), false);
});
test("a check-in after firing reports it and changes nothing", async () => {
  const f = fixture(); await f.start(); await sweepAt(f, 32); const before = f.timer();
  const result = await f.checkIn();
  assert.equal(result.state, "fired"); assert.equal(result.eventId, `sender_${ID}`);
  assert.deepEqual(f.timer(), before); assert.equal(f.records.get(EVENT).status, "active");
});
for (const accountStatus of ["suspended", "disabled", "inactive"]) {
  test(`a ${accountStatus} owner's timer doesn't fire`, async () => {
    const f = fixture(); await f.start({note: "walking home"});
    f.records.set("users/sender", {role: "user", accountStatus}); await sweepAt(f, 32);
    assert.equal(f.timer().state, "owner_inactive"); assert.equal("note" in f.timer(), false);
    assert.equal(f.records.has(EVENT), false); assert.deepEqual(f.sent, []);
  });
}
function addContact(f, id, change = {}, recipient = {}) {
  f.records.set(`users/sender/trustedContacts/${id}`, {name: id, linkedUserId: `r-${id}`, emergencyContact: true, emergencyInAppOptIn: true, ...change});
  f.records.set(`users/r-${id}`, {role: "user", accountStatus: "active", ...recipient});
  f.records.set(`users/r-${id}/emergencySettings/preset`, {receiveInApp: true});
}
test("contacts that can't be alerted are left out, not refused", async () => {
  const f = fixture(); await f.start();
  addContact(f, "added"); addContact(f, "optedout", {emergencyInAppOptIn: false});
  addContact(f, "unlinked", {linkedUserId: null}); addContact(f, "blocked", {}, {accountStatus: "suspended"});
  addContact(f, "off"); f.records.set("users/r-off/emergencySettings/preset", {receiveInApp: false});
  addContact(f, "same", {linkedUserId: "recipient"});
  await sweepAt(f, 32);
  assert.deepEqual(plain(f.records.get(EVENT).recipientIds), ["r-added", "recipient"]);
  assert.deepEqual(plain(f.records.get(EVENT).selectedContactIds), ["added", "contact1"]);
});
test("a contact deleted mid-timer isn't alerted", async () => {
  const f = fixture(); await f.start(); addContact(f, "added"); f.records.delete("users/sender/trustedContacts/contact1");
  await sweepAt(f, 32);
  assert.deepEqual(plain(f.records.get(EVENT).recipientIds), ["r-added"]); assert.equal(f.records.has(NOTICE), false);
});
test("with nobody left it ends without an alert", async () => {
  const f = fixture(); await f.start(); f.records.delete("users/sender/trustedContacts/contact1"); await sweepAt(f, 32);
  assert.equal(f.timer().state, "fired_no_recipients"); assert.equal(f.records.has(EVENT), false);
});
test("at most ten contacts, by name", async () => {
  const f = fixture(); f.records.delete("users/sender/trustedContacts/contact1");
  for (let i = 0; i < 12; i++) addContact(f, `c${String.fromCharCode(97 + i)}`);
  await f.start(); await sweepAt(f, 32);
  assert.equal(f.records.get(EVENT).recipientIds.length, 10);
  assert.ok(!f.records.get(EVENT).selectedContactIds.includes("cl"));
});
test("the newest saved message is used, or the default without one", async () => {
  const changed = fixture(); await changed.start();
  changed.records.set("users/sender/emergencySettings/preset", {message: "New message"}); await sweepAt(changed, 32);
  assert.match(changed.records.get(EVENT).message, /\nNew message$/);
  const none = fixture(); await none.start(); none.records.delete("users/sender/emergencySettings/preset"); await sweepAt(none, 32);
  assert.match(none.records.get(EVENT).message, /\nPlease check on me. I need help.$/);
});
test("a long message is shortened to 1000 characters without splitting an emoji", async () => {
  const f = fixture(); f.records.set("users/sender/emergencySettings/preset", {message: "\u{1F600}".repeat(500)});
  await f.start({note: "n".repeat(200)}); await sweepAt(f, 32);
  const {message} = f.records.get(EVENT);
  assert.ok(message.length <= 1000 && message.length >= 998); assert.ok(message.includes("n".repeat(200)));
  assert.equal(message.isWellFormed(), true);
});
test("it ignores the 30-second limit and doesn't start it", async () => {
  const f = fixture(); await f.start();
  f.clock.now = START + 32 * MINUTE;
  const recent = {lastCreatedAt: timestamp(f.clock.now - 1000)};
  f.records.set("emergencyRateLimits/sender", recent); await f.sweep();
  assert.equal(f.timer().state, "fired"); assert.equal(f.records.get("emergencyRateLimits/sender"), recent);
});
test("an alert that already has the timer's id isn't repeated", async () => {
  const f = fixture(); await f.start(); f.records.set(EVENT, {ownerId: "sender", status: "active"}); await sweepAt(f, 32);
  assert.equal(f.timer().state, "fired"); assert.deepEqual(f.sent, []);
});
test("more than 12 hours late is missed, not sent", async () => {
  const onTime = fixture(); await onTime.start(); await sweepAt(onTime, 32 + 720); assert.equal(onTime.timer().state, "fired");
  const late = fixture(); await late.start(); await sweepAt(late, 32 + 721);
  assert.equal(late.timer().state, "missed"); assert.equal(late.records.has(EVENT), false);
});

// ---------------- sweep: failures and clean-up ----------------

function addOwner(f, uid) {
  for (const key of ["", "/emergencySettings/preset", "/trustedContacts/contact1"]) {
    f.records.set(`users/${uid}${key}`, {...f.records.get(`users/sender${key}`)});
  }
}
test("one timer's failure doesn't stop the others, and it's tried again", async () => {
  const f = fixture(); addOwner(f, "second"); await f.start(); await f.start({timerId: OTHER_ID}, {uid: "second"});
  f.hooks.failOn = "users/sender"; await sweepAt(f, 32);
  assert.equal(f.timer().state, "active"); assert.equal(f.records.get("checkInTimers/second").state, "fired");
  f.hooks.failOn = null; await sweepAt(f, 33); assert.equal(f.timer().state, "fired");
});
test("a push that fails is recorded and the alert stands", async () => {
  const f = fixture(); f.hooks.push = () => { throw new Error("FCM down"); }; await f.start(); await sweepAt(f, 32);
  assert.equal(f.records.get(EVENT).status, "active"); assert.equal(f.records.get(NOTICE).pushStatus, "failed");
  assert.equal("pushPending" in f.timer(), false);
});
async function interrupted() {
  // As if the function stopped right after the alert was saved.
  const f = fixture(); await f.start(); await sweepAt(f, 32);
  f.sent.length = 0;
  f.records.get(`${EVENT}/recipients/recipient`).pushStatus = null;
  f.records.set(TIMER, {...f.records.get(TIMER), pushPending: true, nextActionAt: timestamp(START + 34 * MINUTE)});
  return f;
}
test("an interrupted sweep's pushes are sent later, once", async () => {
  const f = await interrupted();
  await sweepAt(f, 33); assert.deepEqual(f.sent, []);
  await sweepAt(f, 34); await sweepAt(f, 35); assert.deepEqual(f.sent, [alertPush]);
  assert.equal("pushPending" in f.timer(), false);
});
test("the timer waits for its pushes while a sweep is still sending them", async () => {
  const f = fixture(); await f.start(); let during;
  f.hooks.push = () => { during = {...f.timer()}; };
  await sweepAt(f, 32);
  assert.equal(during.pushPending, true); assert.equal(during.nextActionAt, START + 34 * MINUTE);
});
test("nobody already pushed, or whose alert was cancelled, is pushed again", async () => {
  const done = await interrupted(); done.records.get(`${EVENT}/recipients/recipient`).pushStatus = "sent";
  await sweepAt(done, 34); assert.deepEqual(done.sent, []);
  const cancelled = await interrupted(); cancelled.records.get(EVENT).status = "cancelled";
  await sweepAt(cancelled, 34); assert.deepEqual(cancelled.sent, []);
});
test("a new timer waits for an alert still going out", async () => {
  const f = await interrupted();
  await denied(f, "failed-precondition", f.start({timerId: OTHER_ID}), "busy");
});
test("an ended timer is deleted after 24 hours", async () => {
  const f = fixture(); await f.start(); await f.checkIn();
  await sweepAt(f, 24 * 60 - 1); assert.equal(f.timer().state, "checked_in");
  await sweepAt(f, 24 * 60); assert.equal(f.timer(), null);
});
test("the alert can be cancelled like any other", async () => {
  const f = fixture(); await f.start(); await sweepAt(f, 32);
  const result = await f.load("emergencyCancellation.js").cancelEmergencyInAppAlert({auth: {uid: "sender"}, data: {eventId: `sender_${ID}`}});
  assert.equal(result.state, "cancelled"); assert.equal(f.records.get(NOTICE).status, "cancelled");
});
test("pushes hold only a type, and logs hold no note, uid or location", async () => {
  const f = fixture(); f.hooks.push = () => { throw new Error("FCM down"); };
  await f.start({note: "secret note", location: location()});
  for (const minute of [25, 30, 32]) await sweepAt(f, minute);
  assert.equal(f.sent.length, 3);
  for (const message of f.sent) assert.deepEqual(Object.keys(message.data), ["type"]);
  const text = JSON.stringify(f.logs);
  for (const secret of ["secret note", "53.5461", "sender", "recipient"]) assert.ok(!text.includes(secret), secret);
});

// ---------------- duress check-in ----------------

const DURESS_LEAD = "Sent with a duress code. They may be with someone. Don't reply or call in a way " +
  "that could reveal this alert. Consider calling for help instead of calling them.";

test("a duress check-in fires the alert at once instead of ending the timer", async () => {
  const f = fixture(); await f.start({note: "walking home", location: location()}); f.clock.now = START + 5 * MINUTE;
  const result = await f.checkIn({duress: true});
  assert.equal(result.state, "fired"); assert.equal(result.eventId, `sender_${ID}`);
  const event = plain(f.records.get(EVENT));
  assert.equal(event.triggerType, "check_in_timer"); assert.equal(event.status, "active");
  assert.equal(event.message,
    `I checked in on my timer using my duress code. ${DURESS_LEAD} Note: walking home\nPlease check on me.`);
  assert.deepEqual(event.location, location());
  assert.equal(f.records.get(NOTICE).message, event.message);
  assert.deepEqual(f.sent, [alertPush], "same disguised push");
  const timer = f.timer();
  assert.equal(timer.state, "fired"); assert.equal(timer.duress, true);
  assert.equal("note" in timer, false); assert.equal("pushPending" in timer, false);
});
test("a duress check-in is answered like any fired timer, so retries change nothing", async () => {
  const f = fixture(); await f.start(); await f.checkIn({duress: true}); const before = f.timer();
  f.clock.now += MINUTE;
  const again = await f.checkIn({duress: true});
  assert.equal(again.state, "fired"); assert.deepEqual(f.timer(), before);
  assert.equal(f.sent.length, 1);
});
test("a duress check-in leaves an already-fired alert active", async () => {
  const f = fixture(); await f.start(); await sweepAt(f, 32); const before = f.timer();
  const result = await f.checkIn({duress: true});
  assert.equal(result.state, "fired"); assert.deepEqual(f.timer(), before);
  assert.equal(f.records.get(EVENT).status, "active"); assert.equal(f.sent.length, 1);
});
test("a duress check-in can't turn an earlier real check-in into an alert", async () => {
  const f = fixture(); await f.start(); await f.checkIn(); const before = f.timer();
  assert.equal((await f.checkIn({duress: true})).state, "checked_in");
  assert.deepEqual(f.timer(), before); assert.equal(f.records.has(EVENT), false);
});
test("a duress check-in ignores the 30-second limit", async () => {
  const f = fixture(); await f.start();
  f.records.set("emergencyRateLimits/sender", {lastCreatedAt: timestamp(START)});
  assert.equal((await f.checkIn({duress: true})).state, "fired");
});
test("a duress check-in with nobody to alert ends the timer without an alert", async () => {
  const f = fixture(); await f.start();
  f.records.get("users/recipient/emergencySettings/preset").receiveInApp = false;
  const result = await f.checkIn({duress: true});
  assert.equal(result.state, "fired_no_recipients"); assert.equal(result.eventId, null);
  assert.equal(f.records.has(EVENT), false); assert.equal(f.timer().duress, true);
});
test("an interrupted duress push is finished by the sweep", async () => {
  const f = fixture(); await f.start(); f.hooks.push = () => { throw new Error("FCM down"); };
  assert.equal((await f.checkIn({duress: true})).state, "fired");
  f.hooks.push = null; await sweepAt(f, 3);
  assert.equal(f.records.get(EVENT).status, "active");
});
test("duress must be true or left out", async () => {
  const f = fixture(); await f.start();
  for (const duress of [false, "true", 1, null]) await denied(f, "invalid-argument", f.checkIn({duress}));
});
test("a duress check-in still needs the owner's own running timer", async () => {
  const f = fixture(); await f.start();
  await denied(f, "not-found", f.checkIn({timerId: OTHER_ID, duress: true}));
  f.records.set("users/sender", {role: "user", accountStatus: "suspended"});
  await denied(f, "permission-denied", f.checkIn({duress: true}));
});

// =================================================================
// Live location shares (locationShares.js): started here, ended by this sweep
// =================================================================

const SHARE = "locationShares/sender";
const startShare = (f, data = {}, auth = {uid: "sender"}) =>
  f.load("locationShares.js").startLocationShare({auth, data: {contactIds: ["contact1"], durationMinutes: 60, ...data}})
    .then(plain);
const fixNow = (extra = {}) => ({lat: 53.5461, lng: -113.4938, accuracyM: 12, speedMps: 1.4, bearingDeg: 90,
  fixAtMillis: START - 1000, ...extra});

test("starting a share writes it with the server's recipients, times and a new share id", async () => {
  const f = fixture();
  const result = await startShare(f, {location: fixNow()});
  assert.match(result.shareId, /^[0-9a-f-]{36}$/);
  assert.deepEqual({...result, shareId: "x"}, {shareId: "x", startedAtMillis: START,
    expiresAtMillis: START + 60 * MINUTE, recipientCount: 1});
  assert.deepEqual(plain(f.records.get(SHARE)), {ownerId: "sender", ownerDisplayName: "Sam", shareId: result.shareId,
    recipientIds: ["recipient"], selectedContactIds: ["contact1"], active: true, startedAt: START, updatedAt: START,
    expiresAt: START + 60 * MINUTE, lat: 53.5461, lng: -113.4938, accuracyM: 12, speedMps: 1.4, bearingDeg: 90,
    fixAt: START - 1000, trail: []});
});
test("until stopped has no end, and the first position is optional", async () => {
  const f = fixture(); await startShare(f, {durationMinutes: null});
  const share = plain(f.records.get(SHARE));
  assert.equal(share.expiresAt, null); assert.equal("lat" in share, false);
});
test("each offered duration is accepted, anything else refused", async () => {
  for (const minutes of [15, 60, 240]) {
    const f = fixture();
    assert.equal((await startShare(f, {durationMinutes: minutes})).expiresAtMillis, START + minutes * MINUTE);
  }
  for (const minutes of [0, 5, 30, 241, "60", 60.5]) {
    const f = fixture(); await denied(f, "invalid-argument", startShare(f, {durationMinutes: minutes}));
  }
});
test("starting again replaces the share with a new id", async () => {
  const f = fixture(); const first = await startShare(f); f.clock.now += MINUTE;
  const second = await startShare(f, {durationMinutes: 15});
  assert.notEqual(second.shareId, first.shareId);
  assert.equal(plain(f.records.get(SHARE)).expiresAt, START + MINUTE + 15 * MINUTE);
});
test("two contacts linked to one account share once", async () => {
  const f = fixture();
  f.records.set("users/sender/trustedContacts/contact2", {name: "Robin again", linkedUserId: "recipient"});
  await startShare(f, {contactIds: ["contact2", "contact1", "contact1"]});
  assert.deepEqual(plain(f.records.get(SHARE)).recipientIds, ["recipient"]);
  assert.deepEqual(plain(f.records.get(SHARE)).selectedContactIds, ["contact1", "contact2"]);
});
test("only linked contacts with active accounts can be chosen, and the refusal names the contact", async () => {
  const f = fixture();
  f.records.set("users/sender/trustedContacts/unlinked", {name: "Pat"});
  f.records.set("users/sender/trustedContacts/self", {name: "Me", linkedUserId: "sender"});
  f.records.set("users/sender/trustedContacts/gone", {name: "Lee", linkedUserId: "nobody"});
  for (const [contactId, reason] of [["unlinked", "not_linked"], ["self", "not_linked"], ["missing", "not_linked"],
    ["gone", "recipient_inactive"]]) {
    await assert.rejects(startShare(f, {contactIds: ["contact1", contactId]}), (error) =>
      error.code === "failed-precondition" && error.details.reason === reason && error.details.contactId === contactId);
  }
  f.records.set("users/recipient", {role: "user", accountStatus: "suspended"});
  await assert.rejects(startShare(f), (error) => error.details?.reason === "recipient_inactive");
  assert.equal(f.records.has(SHARE), false);
});
test("start refuses signed-out, inactive and malformed requests without writing", async () => {
  const f = fixture();
  await denied(f, "unauthenticated", startShare(f, {}, null));
  await denied(f, "invalid-argument", startShare(f, {recipientIds: ["stranger"]}));
  await denied(f, "invalid-argument", startShare(f, {contactIds: []}));
  await denied(f, "invalid-argument", startShare(f, {contactIds: Array.from({length: 11}, (_, i) => `c${i}`)}));
  await denied(f, "invalid-argument", startShare(f, {contactIds: ["a/b"]}));
  for (const bad of [{lat: 91}, {lng: -181}, {accuracyM: -1}, {speedMps: 151}, {bearingDeg: 361}, {fixAtMillis: 1.5},
    {extra: 1}, {lat: "53"}]) {
    await denied(f, "invalid-argument", startShare(f, {location: fixNow(bad)}));
  }
  await denied(f, "invalid-argument", startShare(f, {location: fixNow({fixAtMillis: START + 2 * MINUTE})}));
  f.records.set("users/sender", {role: "user", accountStatus: "suspended"});
  await denied(f, "permission-denied", startShare(f));
});

test("the sweep ends a share once it expires, deleting everything in it", async () => {
  const f = fixture(); await startShare(f, {durationMinutes: 15, location: fixNow()});
  f.records.set(SHARE, {...f.records.get(SHARE), updatedAt: timestamp(START + 14 * MINUTE)});
  f.clock.now = START + 15 * MINUTE - 1; await f.sweep(); assert.equal(f.records.has(SHARE), true);
  f.clock.now = START + 15 * MINUTE; await f.sweep(); assert.equal(f.records.has(SHARE), false);
});
test("the sweep ends a share with no update for 15 minutes, even one shared until stopped", async () => {
  const f = fixture(); await startShare(f, {durationMinutes: null});
  f.clock.now = START + 15 * MINUTE - 1; await f.sweep(); assert.equal(f.records.has(SHARE), true);
  f.clock.now = START + 15 * MINUTE; await f.sweep(); assert.equal(f.records.has(SHARE), false);
});
test("a share that keeps updating isn't ended", async () => {
  const f = fixture(); await startShare(f, {durationMinutes: null});
  f.records.set(SHARE, {...f.records.get(SHARE), updatedAt: timestamp(START + 50 * MINUTE)});
  f.clock.now = START + 60 * MINUTE; await f.sweep();
  assert.equal(f.records.has(SHARE), true);
});
test("a share restarted between the sweep's query and its transaction stays", async () => {
  const f = fixture(); await startShare(f, {durationMinutes: 15});
  f.clock.now = START + 20 * MINUTE;
  f.hooks.beforeShares = async () => { f.hooks.beforeShares = null; await startShare(f, {durationMinutes: 60}); };
  await f.sweep();
  assert.equal(plain(f.records.get(SHARE)).expiresAt, START + 80 * MINUTE);
});
test("a share failing in the sweep doesn't stop timers, and the log has no location or ids", async () => {
  const f = fixture(); await startShare(f, {durationMinutes: 15, location: fixNow()}); await f.start();
  f.hooks.failOn = SHARE;
  await sweepAt(f, 32);
  assert.equal(f.timer().state, "fired", "the timer still fired");
  assert.equal(f.records.has(SHARE), true, "tried again next minute");
  const text = JSON.stringify(f.logs);
  for (const secret of ["53.5461", "-113.4938", "sender", "recipient"]) assert.ok(!text.includes(secret), secret);
  f.hooks.failOn = null; await sweepAt(f, 33); assert.equal(f.records.has(SHARE), false);
});

// ---------------- email ----------------

const VERIFIED = {uid: "sender", token: {email_verified: true}};
function addEmailContact(f, id = "mail1", fields = {}) {
  f.records.set(`users/sender/trustedContacts/${id}`, {name: "Kim", email: "kim@example.com",
    emergencyContact: true, emergencyEmailOptIn: true, ...fields});
}
const emailDocs = (f) => [...f.records.entries()].filter(([key]) => key.startsWith("mail/"));

test("a verified owner's timer remembers that email is allowed", async () => {
  const f = fixture(); await f.start({}, VERIFIED);
  assert.equal(f.timer().emailOk, true);
  const g = fixture(); await g.start();
  assert.equal("emailOk" in g.timer(), false);
});
test("an email contact alone is enough to start a timer", async () => {
  const f = fixture(); f.records.delete("users/sender/trustedContacts/contact1"); addEmailContact(f);
  assert.equal((await f.start({}, VERIFIED)).reachableContacts, 1);
});
test("without a verified address, an email contact alone isn't enough", async () => {
  const f = fixture(); f.records.delete("users/sender/trustedContacts/contact1"); addEmailContact(f);
  await denied(f, "failed-precondition", f.start(), "no_in_app_contact");
});
test("when the timer fires, opted-in contacts are emailed the check-in message and location", async () => {
  const f = fixture(); addEmailContact(f); addEmailContact(f, "off", {email: "off@example.com", emergencyEmailOptIn: false});
  await f.start({note: "walking home", location: location()}, VERIFIED);
  await sweepAt(f, 32);
  const sent = emailDocs(f);
  assert.equal(sent.length, 1);
  const [[id, mail]] = sent;
  assert.equal(id, `mail/sender_${ID}_alert_0`);
  assert.equal(mail.to, "kim@example.com");
  assert.equal(mail.message.subject, "Please check on Sam");
  assert.equal(mail.message.text, "I set a check-in timer and didn't check in as planned. Note: walking home\n" +
    "Please check on me.\nLocation: https://maps.google.com/?q=53.546100,-113.493800 (accuracy ~25 m)");
  assert.deepEqual(plain(f.records.get(EVENT).emailContactIds), ["mail1"]);
});
test("an email-only timer fires an alert with no in-app recipients", async () => {
  const f = fixture(); f.records.delete("users/sender/trustedContacts/contact1"); addEmailContact(f);
  await f.start({}, VERIFIED); await sweepAt(f, 32);
  assert.equal(f.timer().state, "fired");
  assert.deepEqual(plain(f.records.get(EVENT).recipientIds), []);
  assert.equal(emailDocs(f).length, 1);
});
test("another sweep after firing sends no second email", async () => {
  const f = fixture(); addEmailContact(f); await f.start({}, VERIFIED);
  await sweepAt(f, 32); await sweepAt(f, 40); await sweepAt(f, 24 * 60);
  assert.equal(emailDocs(f).length, 1);
});
test("a duress check-in emails at once, with the duress lead", async () => {
  const f = fixture(); addEmailContact(f); await f.start({}, VERIFIED);
  await f.checkIn({duress: true});
  const [[, mail]] = emailDocs(f);
  assert.match(mail.message.text, /^I checked in on my timer using my duress code\. Sent with a duress code\./);
});
test("a timer started without a verified address emails nobody", async () => {
  const f = fixture(); addEmailContact(f); await f.start(); await sweepAt(f, 32);
  assert.equal(emailDocs(f).length, 0); assert.equal(f.timer().state, "fired");
});
test("the daily email limit applies to check-in alerts too", async () => {
  const f = fixture(); f.records.delete("users/sender/trustedContacts/contact1"); addEmailContact(f);
  await f.start({}, VERIFIED);
  f.records.set("emailLimits/sender", {day: new Date(f.clock.now + 32 * MINUTE).toISOString().slice(0, 10), count: 20});
  await sweepAt(f, 32);
  assert.equal(emailDocs(f).length, 0); assert.equal(f.timer().state, "fired_no_recipients");
});
