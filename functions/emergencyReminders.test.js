const test = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const vm = require("node:vm");

const REQUEST_ID = "12345678-1234-4123-8123-123456789abc";
const EVENT_ID = `sender_${REQUEST_ID}`;
const EVENT = `emergencyEvents/${EVENT_ID}`;
const MINUTE = 60_000;
const START = 1_800_000_000_000;
const DELETE = {sentinel: "delete"};

class HttpsError extends Error {
  constructor(code, message, details) { super(message); this.code = code; this.details = details; }
}
const timestamp = (millis) => ({toMillis: () => millis});
const plain = (value) => JSON.parse(JSON.stringify(value, (_key, v) =>
  v && typeof v.toMillis === "function" ? v.toMillis() : v));

// Two recipients, alerted by the real send function; time is moved by hand.
async function fixture({trigger = "emergency_button", testReminders, testAccount = false} = {}) {
  const clock = {now: START};
  const pushed = [];
  const logs = [];
  const hooks = {afterQuery: null, push: null, failOn: null};
  const records = new Map([
    ["users/sender", {role: "user", accountStatus: "active", displayName: "Sam"}],
    ["users/sender/emergencySettings/preset", {message: "secret message", receiveInApp: false}],
  ]);
  if (testAccount) records.set("emergencyTestAccounts/sender", {});
  for (const id of ["a", "b"]) {
    records.set(`users/sender/trustedContacts/c-${id}`, {name: id, linkedUserId: id, emergencyContact: true, emergencyInAppOptIn: true});
    records.set(`users/${id}`, {role: "user", accountStatus: "active"});
    records.set(`users/${id}/devices/phone`, {token: `token-${id}`});
    records.set(`users/${id}/emergencySettings/preset`, {receiveInApp: true});
  }

  function snapshot(key) {
    const value = records.get(key);
    return {id: key.split("/").pop(), ref: reference(key), exists: value !== undefined,
      data: () => (value ? {...value} : undefined), get: (field) => value?.[field]};
  }
  function query(prefix, filters = []) {
    const read = () => ({docs: [...records.keys()]
      .filter((key) => key.startsWith(`${prefix}/`) && !key.slice(prefix.length + 1).includes("/"))
      .map(snapshot)
      .filter((doc) => filters.every(({field, op, value}) => {
        const actual = doc.get(field);
        if (op === "==") return actual === value;
        if (op === "<=") return actual !== undefined && actual.toMillis() <= value.toMillis();
        throw new Error(`Unexpected operator ${op}`);
      }))});
    return {
      read,
      where: (field, op, value) => query(prefix, [...filters, {field, op, value}]),
      orderBy: () => query(prefix, filters),
      limit: () => query(prefix, filters),
      async get() {
        const result = read();
        if (prefix === "emergencyEvents" && hooks.afterQuery) await hooks.afterQuery();
        return result;
      },
    };
  }
  function write(key, value, merge) {
    const next = merge ? {...records.get(key), ...value} : {...value};
    for (const field of Object.keys(next)) if (next[field] === DELETE) delete next[field];
    records.set(key, next);
  }
  function reference(key) {
    return {id: key.split("/").pop(), path: key, read: () => snapshot(key),
      collection: (name) => collection(`${key}/${name}`),
      async get() { return snapshot(key); },
      async update(value) {
        assert.ok(records.has(key), `update of a missing document: ${key}`);
        write(key, value, true);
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
          set(ref, value, options) { pending.push({kind: "set", key: ref.path, value, merge: options?.merge === true}); },
          update(ref, value) { pending.push({kind: "update", key: ref.path, value, merge: true}); },
        };
        const value = await callback(transaction);
        for (const {kind, key} of pending) {
          if (kind === "create") assert.ok(!records.has(key), `${key} already exists`);
          if (kind === "update") assert.ok(records.has(key), `update of a missing document: ${key}`);
        }
        for (const {key, value: data, merge} of pending) write(key, data, merge);
        return value;
      });
      queue = result.catch(() => {});
      return result;
    },
  };
  const messaging = {async sendEachForMulticast(message) {
    pushed.push(plain(message));
    if (hooks.push) hooks.push();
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
          FieldValue: {serverTimestamp: () => timestamp(clock.now), delete: () => DELETE}};
      }
      if (name === "firebase-admin/messaging") return {getMessaging: () => messaging};
      if (name === "firebase-functions/logger") {
        const log = (text, fields) => logs.push(plain({text, fields: fields ?? null}));
        return {error: log, warn: log};
      }
      if (name.startsWith("./")) return load(`${name.slice(2)}.js`);
      throw new Error(`Unexpected import: ${name}`);
    }};
    sandbox.module.exports = sandbox.exports;
    vm.runInNewContext(fs.readFileSync(path.join(__dirname, file), "utf8"), sandbox, {filename: file});
    modules[file] = sandbox.module.exports;
    return modules[file];
  }
  const {sweepEmergencyReminders} = load("emergencyReminders.js");
  const call = (file, name, uid, data) => load(file)[name]({auth: {uid}, data});
  await call("emergencyAlerts.js", "sendEmergencyInAppAlert", "sender", {requestId: REQUEST_ID, contactIds: ["c-a", "c-b"],
    trigger, ...(testReminders === undefined ? {} : {testReminders})});
  pushed.length = 0;

  return {
    clock, pushed, logs, hooks, records, sweepEmergencyReminders,
    event: () => plain(records.get(EVENT)),
    reminded: (uid) => plain(records.get(`users/${uid}/emergencyNotifications/${EVENT_ID}`)).remindedAt,
    tokens: () => pushed.map((message) => message.tokens[0]).sort(),
    respond: (uid, response) => call("emergencyResponses.js", "respondToEmergencyAlert", uid, {eventId: EVENT_ID, response}),
    cancel: () => call("emergencyCancellation.js", "cancelEmergencyInAppAlert", "sender", {eventId: EVENT_ID}),
    sweep: () => sweepEmergencyReminders(),
    async at(minutes) { clock.now = START + minutes * MINUTE; await sweepEmergencyReminders(); },
  };
}
const at = (minutes) => START + minutes * MINUTE;

// ---------------- timing ----------------

test("the sweep runs every minute on one instance", async () => {
  const {schedule, maxInstances} = (await fixture()).sweepEmergencyReminders.scheduleOptions;
  assert.equal(schedule, "* * * * *"); assert.equal(maxInstances, 1);
});
for (const trigger of ["emergency_button", "cover_gesture", "voice_duress"]) {
  test(`a ${trigger} alert is due its first reminder 5 minutes later`, async () => {
    const f = await fixture({trigger});
    assert.equal(f.event().nextReminderAt, at(5)); assert.equal("testReminders" in f.event(), false);
  });
}
test("reminders go out at 5 and 10 minutes, then stop", async () => {
  const f = await fixture();
  await f.at(4.9); assert.deepEqual(f.tokens(), []);
  await f.at(5); assert.deepEqual(f.tokens(), ["token-a", "token-b"]);
  for (const minute of [6, 9.9]) await f.at(minute);
  assert.equal(f.pushed.length, 2);
  await f.at(10); assert.equal(f.pushed.length, 4);
  for (const minute of [11, 14, 16, 60]) await f.at(minute);
  assert.equal(f.pushed.length, 4);
  assert.deepEqual(f.event().remindersSentAt, [at(5), at(10)]);
  assert.equal(f.event().unansweredAt, at(10)); assert.equal("nextReminderAt" in f.event(), false);
});
test("the second reminder keeps its time when the first was late", async () => {
  const f = await fixture(); await f.at(6.5);
  assert.equal(f.event().nextReminderAt, at(10)); assert.equal("unansweredAt" in f.event(), false);
});
test("a late sweep with both due sends one reminder", async () => {
  const f = await fixture(); await f.at(12); await f.at(13);
  assert.deepEqual(f.tokens(), ["token-a", "token-b"]);
  assert.deepEqual(f.event().remindersSentAt, [at(12)]); assert.equal(f.event().unansweredAt, at(12));
});
test("after 15 minutes nothing is sent", async () => {
  const just = await fixture(); await just.at(15); assert.equal(just.pushed.length, 2);
  const late = await fixture(); await late.at(15.1);
  assert.deepEqual(late.pushed, []);
  for (const field of ["nextReminderAt", "remindersSentAt", "unansweredAt"]) assert.equal(field in late.event(), false, field);
});
test("the reminded recipients' inbox records get the time", async () => {
  const f = await fixture(); await f.at(5);
  assert.equal(f.reminded("a"), at(5)); assert.equal(f.reminded("b"), at(5));
  await f.at(10); assert.equal(f.reminded("a"), at(10));
});
test("the push is the alert's own, with only a type", async () => {
  const f = await fixture(); await f.at(5);
  for (const message of f.pushed) {
    assert.deepEqual(message, {tokens: message.tokens, data: {type: "emergency_alert"}, android: {priority: "high"}});
  }
});
test("an alert from before reminders existed is never reminded", async () => {
  const f = await fixture(); delete f.records.get(EVENT).nextReminderAt; await f.at(5); await f.at(10);
  assert.deepEqual(f.pushed, []); assert.equal("remindersSentAt" in f.event(), false);
});

// ---------------- who ----------------

test("seen isn't a response", async () => {
  const f = await fixture(); await f.respond("a", "seen"); await f.at(5);
  assert.deepEqual(f.tokens(), ["token-a", "token-b"]);
});
test("someone who can't help isn't reminded", async () => {
  const f = await fixture(); await f.respond("a", "cant_help"); await f.at(5);
  assert.deepEqual(f.tokens(), ["token-b"]); assert.equal(f.reminded("a"), undefined);
});
test("with nobody left to remind, no time is recorded but it still counts as unanswered", async () => {
  const f = await fixture(); await f.respond("a", "cant_help"); await f.respond("b", "cant_help");
  await f.at(5); await f.at(10);
  assert.deepEqual(f.pushed, []); assert.equal("remindersSentAt" in f.event(), false);
  assert.equal(f.event().unansweredAt, at(10));
});
test("inactive recipients and missing inbox records are left out", async () => {
  const f = await fixture(); f.records.set("users/a", {role: "user", accountStatus: "suspended"}); await f.at(5);
  assert.deepEqual(f.tokens(), ["token-b"]);
  f.records.delete(`users/b/emergencyNotifications/${EVENT_ID}`); await f.at(10);
  assert.equal(f.pushed.length, 1); assert.equal(f.event().unansweredAt, at(10));
});

// ---------------- stopping ----------------

for (const response of ["calling", "on_my_way"]) {
  test(`${response} stops the reminders at once, for everyone`, async () => {
    const f = await fixture(); await f.at(5); f.pushed.length = 0;
    await f.respond("a", response);
    assert.equal("nextReminderAt" in f.event(), false, "removed by the response itself");
    await f.at(10); assert.deepEqual(f.pushed, []); assert.equal("unansweredAt" in f.event(), false);
  });
  test(`${response} stops them for good, even if changed to can't help`, async () => {
    const f = await fixture(); await f.respond("a", response); await f.respond("a", "cant_help");
    await f.at(5); await f.at(10); assert.deepEqual(f.pushed, []);
  });
}
for (const response of ["seen", "cant_help"]) {
  test(`${response} doesn't stop them`, async () => {
    const f = await fixture(); await f.respond("a", response); assert.equal(f.event().nextReminderAt, at(5));
  });
}
test("a response that somehow left the reminder due still stops it", async () => {
  const f = await fixture(); f.records.get(`${EVENT}/recipients/a`).response = "calling"; await f.at(5);
  assert.deepEqual(f.pushed, []); assert.equal("nextReminderAt" in f.event(), false);
});
test("cancelling stops them", async () => {
  const f = await fixture(); await f.cancel(); f.pushed.length = 0; await f.at(5); await f.at(10);
  assert.deepEqual(f.pushed, []);
  for (const field of ["nextReminderAt", "remindersSentAt", "unansweredAt"]) assert.equal(field in f.event(), false, field);
});
test("cancelling between the two reminders stops the second", async () => {
  const f = await fixture(); await f.at(5); await f.cancel(); f.pushed.length = 0; await f.at(10);
  assert.deepEqual(f.pushed, []); assert.deepEqual(f.event().remindersSentAt, [at(5)]);
});
for (const accountStatus of ["suspended", "disabled", "inactive"]) {
  test(`a ${accountStatus} sender's alert isn't reminded`, async () => {
    const f = await fixture(); f.records.set("users/sender", {role: "user", accountStatus}); await f.at(5);
    assert.deepEqual(f.pushed, []); assert.equal("nextReminderAt" in f.event(), false);
  });
}
test("a deleted sender's alert isn't reminded", async () => {
  const f = await fixture(); f.records.delete("users/sender"); await f.at(5); assert.deepEqual(f.pushed, []);
});

// ---------------- overlapping and failing ----------------

test("overlapping sweeps send each reminder once", async () => {
  const f = await fixture(); f.clock.now = at(5);
  await Promise.all([f.sweep(), f.sweep(), f.sweep()]);
  assert.deepEqual(f.tokens(), ["token-a", "token-b"]); assert.deepEqual(f.event().remindersSentAt, [at(5)]);
  f.clock.now = at(10); await Promise.all([f.sweep(), f.sweep()]);
  assert.equal(f.pushed.length, 4);
});
for (const [name, change] of Object.entries({
  "a cancellation": (f) => f.cancel(),
  "a response": (f) => f.respond("b", "on_my_way"),
})) {
  test(`${name} between the query and the transaction stops it`, async () => {
    const f = await fixture(); f.clock.now = at(5);
    f.hooks.afterQuery = async () => { f.hooks.afterQuery = null; await change(f); f.pushed.length = 0; };
    await f.sweep(); assert.deepEqual(f.pushed, []);
  });
}
test("it's saved before the push, so a failed push isn't repeated", async () => {
  const f = await fixture(); let saved;
  f.hooks.push = () => { saved ??= f.event().nextReminderAt; throw new Error("FCM down"); };
  await f.at(5); await f.at(6);
  assert.equal(saved, at(10)); assert.equal(f.pushed.length, 2); assert.deepEqual(f.event().remindersSentAt, [at(5)]);
});
test("one alert's failure doesn't stop the others, and it's tried again", async () => {
  const f = await fixture();
  f.records.set("emergencyEvents/other", {ownerId: "other", status: "active", startedAt: timestamp(START), nextReminderAt: timestamp(at(5))});
  f.records.set("users/other", {accountStatus: "active"});
  f.hooks.failOn = "users/sender"; await f.at(5);
  assert.deepEqual(f.pushed, []); assert.equal(plain(f.records.get("emergencyEvents/other")).nextReminderAt, at(10));
  f.hooks.failOn = null; await f.at(6); assert.equal(f.pushed.length, 2);
});
test("an alert without a start time is dropped, not retried forever", async () => {
  const f = await fixture(); delete f.records.get(EVENT).startedAt; await f.at(5);
  assert.deepEqual(f.pushed, []); assert.equal("nextReminderAt" in f.event(), false);
});
test("logs hold no uid, message or event id", async () => {
  const f = await fixture(); f.hooks.failOn = "users/sender"; await f.at(5);
  f.hooks.failOn = null; f.hooks.push = () => { throw new Error("FCM down"); }; await f.at(6);
  const text = JSON.stringify(f.logs);
  for (const secret of ["sender", "secret message", "token-", REQUEST_ID]) assert.ok(!text.includes(secret), secret);
});

// ---------------- short test reminders ----------------

test("a listed test account's debug build gets reminders at 1 and 2 minutes", async () => {
  const f = await fixture({testReminders: true, testAccount: true});
  assert.equal(f.event().nextReminderAt, at(1));
  await f.at(1); await f.at(2);
  assert.deepEqual(f.event().remindersSentAt, [at(1), at(2)]); assert.equal(f.event().unansweredAt, at(2));
});
test("asking for it without being listed changes nothing, and the alert still goes out", async () => {
  const f = await fixture({testReminders: true});
  assert.equal(f.event().status, "active"); assert.equal(f.event().nextReminderAt, at(5));
  assert.equal("testReminders" in f.event(), false);
});
for (const testReminders of [undefined, false, null, "true", 1, {}]) {
  test(`a listed account sending ${JSON.stringify(testReminders)} gets the normal times`, async () => {
    const f = await fixture({testReminders, testAccount: true}); assert.equal(f.event().nextReminderAt, at(5));
  });
}
