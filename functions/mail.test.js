const test = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const vm = require("node:vm");

const NOW = 1_800_000_000_000;
const plain = (value) => JSON.parse(JSON.stringify(value, (_key, v) =>
  v && typeof v.toMillis === "function" ? v.toMillis() : v));

function load({profile = {}, user = {email: "me@example.com", emailVerified: true}} = {}) {
  const records = new Map([["users/me", profile]]);
  const logs = [];
  const ref = (p) => ({path: p,
    async get() { const v = records.get(p); return {exists: v !== undefined, get: (f) => v?.[f]}; },
    async create(data) {
      if (records.has(p)) throw Object.assign(new Error("exists"), {code: 6});
      records.set(p, plain(data));
    }});
  const db = {collection: (name) => ({doc: (id) => ref(`${name}/${id}`)})};
  class FakeDate extends Date { static now() { return NOW; } }
  const sandbox = {exports: {}, module: {}, Date: FakeDate, require(name) {
    if (name === "firebase-admin/firestore") {
      return {getFirestore: () => db, Timestamp: {fromMillis: (millis) => ({toMillis: () => millis})},
        FieldValue: {serverTimestamp: () => "now"}};
    }
    if (name === "firebase-functions/logger") return {warn: (text, fields) => logs.push({text, fields})};
    if (name === "firebase-admin/auth") return {getAuth: () => ({getUser: async (uid) => ({uid, ...user})})};
    throw new Error(`Unexpected import: ${name}`);
  }};
  sandbox.module.exports = sandbox.exports;
  vm.runInNewContext(fs.readFileSync(path.join(__dirname, "mail.js"), "utf8"), sandbox);
  return {mail: sandbox.module.exports, records, logs};
}

test("subjects lose line breaks and control characters, so no header can be added", () => {
  const {mail} = load();
  assert.equal(mail.cleanSubject("Please check on Sam\r\nBcc: attacker@example.com"),
    "Please check on Sam Bcc: attacker@example.com");
  assert.equal(mail.cleanSubject("a\u0000b\tc"), "a b c");
});

test("subjects and bodies are capped", () => {
  const {mail} = load();
  assert.equal(mail.cleanSubject("x".repeat(500)).length, 150);
  assert.equal(mail.cleanText("y".repeat(9000)).length, 5000);
});

test("bodies keep line breaks but drop other control characters", () => {
  const {mail} = load();
  assert.equal(mail.cleanText("one\r\ntwo\u0007\rthree"), "one\ntwo\nthree");
});

test("a mail doc is plain text only and expires a day later", () => {
  const {mail} = load();
  const doc = plain(mail.mailDoc({to: "a@example.com", subject: "S\nT", text: "Body"}, NOW));
  assert.deepEqual(doc, {to: "a@example.com", message: {subject: "S T", text: "Body"}, expireAt: NOW + 86400000});
  assert.equal("html" in doc.message, false);
});

test("bad addresses are refused", () => {
  const {mail} = load();
  for (const to of ["", "no-at-sign", "a@b", "a b@example.com", "a@example.com\r\nBcc: x@y.z", null]) {
    assert.throws(() => mail.mailDoc({to, subject: "s", text: "t"}), /Invalid email/);
  }
});

test("the location line matches the app's SMS line (shared fixture)", () => {
  const {mail} = load();
  const lines = fs.readFileSync(path.join(__dirname, "testdata", "location-lines.txt"), "utf8")
    .split(/\r?\n/).filter((line) => line && !line.startsWith("#"));
  assert.ok(lines.length >= 4);
  for (const line of lines) {
    const [input, expected] = line.split("|");
    const [latitude, longitude, accuracyMeters] = input.split(",").map(Number);
    assert.equal(mail.locationLine({latitude, longitude, accuracyMeters, capturedAtMillis: 1}), expected);
  }
});

test("alert email: neutral subject, the message, then the location", () => {
  const {mail} = load();
  const email = mail.alertEmail("Sam", " Please check on me. ", {latitude: 53.5461, longitude: -113.4938, accuracyMeters: 25});
  assert.equal(email.subject, "Please check on Sam");
  assert.equal(email.text, "Please check on me.\nLocation: https://maps.google.com/?q=53.546100,-113.493800 (accuracy ~25 m)");
  assert.equal(mail.alertEmail("", "Help", null).subject, "Please check on someone you know");
  assert.equal(mail.alertEmail("", "Help", null).text, "Help");
  assert.doesNotMatch(email.subject + email.text, /amica|weather/i);
});

test("okay email uses the same words as the okay text", () => {
  const {mail} = load();
  assert.deepEqual(plain(mail.okayEmail("Sam")),
    {subject: "Update from Sam", text: "Update: I'm okay now. You can ignore my last message."});
});

test("addresses are de-duplicated case-insensitively", () => {
  const {mail} = load();
  assert.deepEqual(plain(mail.distinctAddresses(["A@x.com", "a@x.com ", "b@x.com"])), ["a@x.com", "b@x.com"]);
});

test("account notice: nothing unless the user turned account emails on", async () => {
  for (const profile of [{}, {securityEmailOptIn: false}, {securityEmailOptIn: "true"}]) {
    const {mail, records} = load({profile});
    assert.equal(await mail.sendAccountNotice("me", "paused", "x"), false);
    assert.equal(records.has("mail/notice_x"), false);
  }
});

test("account notice: only to a verified sign-in address", async () => {
  const {mail, records} = load({profile: {securityEmailOptIn: true}, user: {email: "me@example.com", emailVerified: false}});
  assert.equal(await mail.sendAccountNotice("me", "paused", "x"), false);
  assert.equal(records.has("mail/notice_x"), false);
});

test("account notice: neutral subject and text, sent once per id", async () => {
  const {mail, records} = load({profile: {securityEmailOptIn: true}});
  assert.equal(await mail.sendAccountNotice("me", "connection_request", "request_1"), true);
  const doc = records.get("mail/notice_request_1");
  assert.equal(doc.to, "me@example.com");
  assert.equal(doc.message.subject, "Account notice");
  assert.doesNotMatch(doc.message.text, /amica|safety|emergency|abuse|support worker/i);
  assert.equal(await mail.sendAccountNotice("me", "connection_request", "request_1"), false);
});
