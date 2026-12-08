// Security rules for email: the server-only mail, emailLimits and emailAlerts
// collections, the per-contact emergencyEmailOptIn, and the profile's
// securityEmailOptIn.
//
// Run through the emulator, for example:
//   firebase emulators:exec --project demo-deals-rules --config firebase.rules-test.json --only firestore \
//     "node --test tests/firestore/email.rules.test.cjs"

const {test, before, beforeEach, after} = require("node:test");
const fs = require("node:fs");
const path = require("node:path");

const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");

const {
  doc, collection, getDoc, getDocs, setDoc, updateDoc, deleteDoc,
} = require("firebase/firestore");

let environment;

const OWNER = "owner";
const ADMIN = "admin";
const CONTACT_PATH = `users/${OWNER}/trustedContacts/c1`;

const serverOnly = {
  "mail/m1": {to: "kim@example.com", message: {subject: "Please check on Sam", text: "Help"}, expireAt: new Date()},
  [`emailLimits/${OWNER}`]: {day: "2026-12-07", count: 3},
  [`emailAlerts/${OWNER}_e1`]: {ownerId: OWNER, to: ["kim@example.com"], senderName: "Sam"},
};

before(async () => {
  const address = process.env.FIRESTORE_EMULATOR_HOST;
  if (!address) throw new Error("Run this test through the Firestore emulator.");
  const [host, port] = address.split(":");
  environment = await initializeTestEnvironment({
    projectId: "demo-deals-rules",
    firestore: {
      host,
      port: Number(port),
      rules: fs.readFileSync(path.resolve(__dirname, "../../firestore.rules"), "utf8"),
    },
  });
});

beforeEach(async () => {
  await environment.clearFirestore();
  await environment.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await setDoc(doc(db, "users", OWNER), {role: "user", accountStatus: "active", email: "owner@example.com"});
    await setDoc(doc(db, "users", ADMIN), {role: "admin", accountStatus: "active"});
    await setDoc(doc(db, CONTACT_PATH), {name: "Kim", email: "kim@example.com", emergencyContact: true});
    for (const [docPath, data] of Object.entries(serverOnly)) await setDoc(doc(db, docPath), data);
  });
});

after(async () => {
  if (environment) await environment.cleanup();
});

const dbFor = (uid) => environment.authenticatedContext(uid, {email: `${uid}@example.com`}).firestore();

// ---------------- server-only collections ----------------

for (const docPath of Object.keys(serverOnly)) {
  const [name, id] = docPath.split("/");
  for (const [who, db] of [["the owner", () => dbFor(OWNER)], ["an active admin", () => dbFor(ADMIN)],
    ["a signed-out visitor", () => environment.unauthenticatedContext().firestore()]]) {
    test(`${who} can't read, list or write ${name}`, async () => {
      const client = db();
      await assertFails(getDoc(doc(client, name, id)));
      await assertFails(getDocs(collection(client, name)));
      await assertFails(setDoc(doc(client, name, "new"), {to: "x@example.com"}));
      await assertFails(updateDoc(doc(client, name, id), {count: 0}));
      await assertFails(deleteDoc(doc(client, name, id)));
    });
  }
}

test("a client can't queue mail to an address of its choosing", async () => {
  await assertFails(setDoc(doc(dbFor(OWNER), "mail", "spam"),
    {to: "victim@example.com", message: {subject: "Hi", text: "Spam"}}));
});

// ---------------- emergencyEmailOptIn ----------------

test("an emergency contact with a valid email can be set to get emails", async () => {
  await assertSucceeds(updateDoc(doc(dbFor(OWNER), CONTACT_PATH), {emergencyEmailOptIn: true}));
});

test("email can't be turned on for a contact that isn't an emergency contact", async () => {
  await assertFails(updateDoc(doc(dbFor(OWNER), CONTACT_PATH), {emergencyContact: false, emergencyEmailOptIn: true}));
});

test("email can't be turned on without a valid address", async () => {
  for (const email of ["", "not-an-address", "a@b", "a b@example.com"]) {
    await assertFails(updateDoc(doc(dbFor(OWNER), CONTACT_PATH), {email, emergencyEmailOptIn: true}));
  }
});

test("emergencyEmailOptIn must be true or false", async () => {
  await assertFails(updateDoc(doc(dbFor(OWNER), CONTACT_PATH), {emergencyEmailOptIn: "yes"}));
});

test("only the owner can turn email on for their contact", async () => {
  await assertFails(updateDoc(doc(dbFor(ADMIN), CONTACT_PATH), {emergencyEmailOptIn: true}));
});

// ---------------- securityEmailOptIn ----------------

test("the owner can turn account emails on and off", async () => {
  const ref = doc(dbFor(OWNER), "users", OWNER);
  await assertSucceeds(updateDoc(ref, {securityEmailOptIn: true}));
  await assertSucceeds(updateDoc(ref, {securityEmailOptIn: false}));
});

test("securityEmailOptIn must be true or false", async () => {
  for (const value of ["true", 1, null]) {
    await assertFails(updateDoc(doc(dbFor(OWNER), "users", OWNER), {securityEmailOptIn: value}));
  }
});

test("nobody else can change an account's email setting", async () => {
  await assertFails(updateDoc(doc(dbFor(ADMIN), "users", OWNER), {securityEmailOptIn: true}));
});

test("other profile edits still work without the field", async () => {
  await assertSucceeds(updateDoc(doc(dbFor(OWNER), "users", OWNER), {displayName: "Sam"}));
});
