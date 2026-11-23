const test = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const vm = require("node:vm");

class HttpsError extends Error {
  constructor(code, message) { super(message); this.code = code; }
}
const DELETE = Symbol("delete");
const GENERIC = {
  linked: false,
  message: "Not linked yet: both people need to add each other's email, then tap Link.",
};

// In-memory Firestore: documents keyed by path, plus a fake Auth directory.
function fixture({authUsers, now = 1_800_000_000_000} = {}) {
  const records = new Map([
    ["users/alice", {role: "user", accountStatus: "active"}],
    ["users/bob", {role: "support", accountStatus: "active"}],
    ["users/alice/trustedContacts/c-bob", {name: "Bob", email: " Bob@Example.com "}],
    ["users/bob/trustedContacts/c-alice", {name: "Alice", email: "alice@example.com"}],
  ]);
  const directory = authUsers ?? {
    "bob@example.com": {uid: "bob", emailVerified: true},
    "alice@example.com": {uid: "alice", emailVerified: true},
  };
  const lookups = [];

  const snapshot = (p) => {
    const data = records.get(p);
    return {id: p.split("/").pop(), ref: doc(p), exists: data !== undefined, get: (f) => data?.[f]};
  };
  function doc(p) {
    return {kind: "doc", path: p, collection: (name) => collection(`${p}/${name}`), get: async () => snapshot(p)};
  }
  function collection(p, filters = [], max = Infinity) {
    return {
      kind: "query", doc: (id) => doc(`${p}/${id}`),
      where: (field, op, value) => { assert.equal(op, "=="); return collection(p, [...filters, [field, value]], max); },
      limit: (n) => collection(p, filters, n),
      get: async () => ({docs: [...records.keys()]
        .filter((k) => k.startsWith(`${p}/`) && !k.slice(p.length + 1).includes("/"))
        .filter((k) => filters.every(([f, v]) => records.get(k)[f] === v))
        .sort().slice(0, max).map(snapshot)}),
    };
  }
  function apply(p, data, merge) {
    const next = merge ? {...records.get(p)} : {};
    for (const [k, v] of Object.entries(data)) {
      if (v === DELETE) delete next[k]; else next[k] = v;
    }
    records.set(p, next);
  }
  const db = {
    collection: (name) => collection(name),
    async runTransaction(callback) {
      const writes = [];
      const result = await callback({
        get: async (target) => { assert.equal(writes.length, 0, "reads before writes"); return target.get(); },
        update: (ref, data) => writes.push([ref.path, data, true]),
        set: (ref, data) => writes.push([ref.path, data, false]),
      });
      for (const [p, , merge] of writes) if (merge) assert.ok(records.has(p), `update of missing ${p}`);
      for (const [p, data, merge] of writes) apply(p, data, merge);
      return result;
    },
  };
  const auth = {async getUserByEmail(email) {
    lookups.push(email);
    const user = directory[email];
    if (!user) throw Object.assign(new Error("no user"), {code: "auth/user-not-found"});
    return user;
  }};

  const sandbox = {exports: {}, Date: {now: () => fixtureState.now}, require(name) {
    if (name === "firebase-functions/v2/https") return {onCall: (_, handler) => handler, HttpsError};
    if (name === "firebase-admin/firestore") return {getFirestore: () => db,
      FieldValue: {delete: () => DELETE},
      Timestamp: {fromMillis: (ms) => ({toMillis: () => ms})}};
    if (name === "firebase-admin/auth") return {getAuth: () => auth};
    if (name === "firebase-functions/logger") return {error() {}};
    throw new Error(`Unexpected import: ${name}`);
  }};
  const fixtureState = {now};
  vm.runInNewContext(fs.readFileSync(path.join(__dirname, "contactLinking.js"), "utf8"), sandbox);

  const caller = (uid, email, verified = true) => ({uid, token: {email, email_verified: verified}});
  return {
    records, lookups, state: fixtureState, handlers: sandbox.exports,
    link: (uid = "alice", contactId = "c-bob", opts = {}) => sandbox.exports.linkTrustedContact({
      auth: caller(uid, opts.email ?? `${uid}@example.com`, opts.verified ?? true),
      data: "data" in opts ? opts.data : {contactId},
    }).then((r) => JSON.parse(JSON.stringify(r))),
    unlink: (uid = "alice", contactId = "c-bob") => sandbox.exports.unlinkTrustedContact({
      auth: caller(uid, `${uid}@example.com`), data: {contactId},
    }).then((r) => JSON.parse(JSON.stringify(r))),
  };
}
const linked = (f, p) => f.records.get(p).linkedUserId;
const rejects = (promise, code) => assert.rejects(promise, (e) => e.code === code);

// ---------------- mutual consent ----------------

test("mutual contacts link both sides in one call", async () => {
  const f = fixture();
  assert.deepEqual(await f.link(), {linked: true});
  assert.equal(linked(f, "users/alice/trustedContacts/c-bob"), "bob");
  assert.equal(linked(f, "users/bob/trustedContacts/c-alice"), "alice");
  assert.deepEqual(f.lookups, ["bob@example.com"], "the contact email is trimmed and lowercased");
});

test("email case and spaces on the other side still match", async () => {
  const f = fixture(); f.records.get("users/bob/trustedContacts/c-alice").email = "  ALICE@example.COM";
  assert.deepEqual(await f.link(), {linked: true});
});

test("one-sided contact does nothing and returns the generic result", async () => {
  const f = fixture(); f.records.delete("users/bob/trustedContacts/c-alice");
  f.records.set("users/bob/trustedContacts/c-other", {email: "someone@example.com"});
  assert.deepEqual(await f.link(), GENERIC);
  assert.equal(linked(f, "users/alice/trustedContacts/c-bob"), undefined);
  assert.equal(linked(f, "users/bob/trustedContacts/c-other"), undefined);
});

test("linking again is idempotent", async () => {
  const f = fixture(); await f.link();
  assert.deepEqual(await f.link(), {linked: true});
  assert.deepEqual(await f.link("bob", "c-alice"), {linked: true});
});

// ---------------- generic response ----------------

for (const [label, setup] of [
  ["an email with no account", (f) => { f.records.get("users/alice/trustedContacts/c-bob").email = "nobody@example.com"; }],
  ["an inactive target", (f) => { f.records.get("users/bob").accountStatus = "suspended"; }],
  ["a target with an unknown role", (f) => { f.records.get("users/bob").role = "legacy"; }],
  ["a target with no profile", (f) => { f.records.delete("users/bob"); }],
  ["no reverse contact", (f) => { f.records.delete("users/bob/trustedContacts/c-alice"); }],
]) {
  test(`${label} gets the same generic result and writes nothing`, async () => {
    const f = fixture(); setup(f);
    const before = JSON.stringify([...f.records].filter(([k]) => !k.startsWith("contactLinkLimits/")));
    assert.deepEqual(await f.link(), GENERIC);
    assert.equal(JSON.stringify([...f.records].filter(([k]) => !k.startsWith("contactLinkLimits/"))), before);
  });
}

test("a target whose email isn't verified is refused generically", async () => {
  const f = fixture({authUsers: {"bob@example.com": {uid: "bob", emailVerified: false}}});
  assert.deepEqual(await f.link(), GENERIC);
  assert.equal(linked(f, "users/bob/trustedContacts/c-alice"), undefined);
});

// ---------------- refusals about the caller's own account ----------------

test("self-link is refused without a lookup", async () => {
  const f = fixture(); f.records.get("users/alice/trustedContacts/c-bob").email = " ALICE@example.com";
  await rejects(f.link(), "failed-precondition");
  assert.deepEqual(f.lookups, []);
});

test("an Auth account mapped back to the caller is never linked", async () => {
  const f = fixture({authUsers: {"bob@example.com": {uid: "alice", emailVerified: true}}});
  assert.deepEqual(await f.link(), GENERIC);
});

test("caller with an unverified email is refused before any lookup", async () => {
  const f = fixture();
  await rejects(f.link("alice", "c-bob", {verified: false}), "failed-precondition");
  assert.deepEqual(f.lookups, []);
  assert.equal(f.records.has("contactLinkLimits/alice"), false);
});

test("inactive caller is refused", async () => {
  const f = fixture(); f.records.get("users/alice").accountStatus = "disabled";
  await rejects(f.link(), "permission-denied");
  assert.deepEqual(f.lookups, []);
});

test("contact without an email is refused", async () => {
  const f = fixture(); f.records.get("users/alice/trustedContacts/c-bob").email = "  ";
  await rejects(f.link(), "failed-precondition");
});

test("missing contact is refused", async () => rejects(fixture().link("alice", "nope"), "not-found"));
test("signed-out caller is refused", async () => {
  const f = fixture();
  await rejects(f.handlers.linkTrustedContact({data: {contactId: "c-bob"}}), "unauthenticated");
  await rejects(f.handlers.unlinkTrustedContact({data: {contactId: "c-bob"}}), "unauthenticated");
});
for (const data of [{}, {contactId: "a/b"}, {contactId: ""}, {contactId: "c-bob", linkedUserId: "bob"}, null]) {
  test(`invalid request ${JSON.stringify(data)} is rejected`, async () =>
    rejects(fixture().link("alice", "c-bob", {data}), "invalid-argument"));
}

// ---------------- rate limit ----------------

test("the 11th attempt within an hour is refused, every attempt counts", async () => {
  const f = fixture(); f.records.delete("users/bob/trustedContacts/c-alice");
  for (let i = 0; i < 10; i++) assert.deepEqual(await f.link(), GENERIC);
  await rejects(f.link(), "resource-exhausted");
  assert.equal(f.lookups.length, 10, "a refused attempt doesn't look anything up");
});

test("the limit resets after an hour", async () => {
  const f = fixture();
  for (let i = 0; i < 10; i++) await f.link();
  f.state.now += 60 * 60 * 1000;
  assert.deepEqual(await f.link(), {linked: true});
});

test("the limit is per caller", async () => {
  const f = fixture();
  for (let i = 0; i < 10; i++) await f.link();
  assert.deepEqual(await f.link("bob", "c-alice"), {linked: true});
});

// ---------------- unlink ----------------

test("unlink clears both sides and turns off in-app delivery", async () => {
  const f = fixture(); await f.link();
  for (const p of ["users/alice/trustedContacts/c-bob", "users/bob/trustedContacts/c-alice"]) {
    Object.assign(f.records.get(p), {emergencyContact: true, emergencyInAppOptIn: true});
  }
  f.records.set("users/bob/trustedContacts/c-carol", {email: "carol@example.com", linkedUserId: "carol"});

  assert.deepEqual(await f.unlink(), {unlinked: true});
  for (const p of ["users/alice/trustedContacts/c-bob", "users/bob/trustedContacts/c-alice"]) {
    assert.equal(Object.hasOwn(f.records.get(p), "linkedUserId"), false);
    assert.equal(f.records.get(p).emergencyInAppOptIn, false);
    assert.equal(f.records.get(p).emergencyContact, true, "other fields are kept");
  }
  assert.equal(linked(f, "users/bob/trustedContacts/c-carol"), "carol", "unrelated links are untouched");
});

test("unlink from the other side works too", async () => {
  const f = fixture(); await f.link();
  await f.unlink("bob", "c-alice");
  assert.equal(linked(f, "users/alice/trustedContacts/c-bob"), undefined);
});

test("unlink of a one-sided (console-set) link clears only the caller's side", async () => {
  const f = fixture(); f.records.get("users/alice/trustedContacts/c-bob").linkedUserId = "bob";
  await f.unlink();
  assert.equal(linked(f, "users/alice/trustedContacts/c-bob"), undefined);
  assert.equal(Object.hasOwn(f.records.get("users/bob/trustedContacts/c-alice"), "emergencyInAppOptIn"), false);
});

test("unlink of an unlinked contact is a harmless no-op", async () => {
  const f = fixture(); const before = JSON.stringify([...f.records]);
  assert.deepEqual(await f.unlink(), {unlinked: true});
  assert.equal(JSON.stringify([...f.records]), before);
});

test("unlink of a missing contact is refused", async () => rejects(fixture().unlink("alice", "nope"), "not-found"));
