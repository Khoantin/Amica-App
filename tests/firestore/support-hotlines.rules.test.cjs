// Security rules for users/{uid}/supportHotlines, the user's own saved hotlines.
//
// Run through the emulator, for example:
//   firebase emulators:exec --project demo-deals-rules --config firebase.rules-test.json --only firestore \
//     "node --test tests/firestore/support-hotlines.rules.test.cjs"

const {test, before, beforeEach, after} = require("node:test");
const fs = require("node:fs");
const path = require("node:path");

const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");

const {doc, setDoc, updateDoc, serverTimestamp} = require("firebase/firestore");

let environment;

const UID = "alice";
const OLD_ID = "old-hotline";

function ownerDb(uid = UID) {
  return environment.authenticatedContext(uid).firestore();
}

function hotline(overrides = {}) {
  return {
    name: "Crisis line",
    phoneNumber: "211",
    notes: "",
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
    ...overrides,
  };
}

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
  // A hotline saved before hoursNote and open24x7 existed.
  await environment.withSecurityRulesDisabled(async (context) => {
    await setDoc(doc(context.firestore(), "users", UID, "supportHotlines", OLD_ID), {
      name: "Old line", phoneNumber: "211", notes: "",
      createdAt: new Date("2026-01-01"), updatedAt: new Date("2026-01-01"),
    });
  });
});

after(async () => {
  if (environment) await environment.cleanup();
});

function newRef(db = ownerDb()) {
  return doc(db, "users", UID, "supportHotlines", "new-hotline");
}

test("owner can save a hotline with hours and 24/7", async () => {
  await assertSucceeds(setDoc(newRef(), hotline({hoursNote: "Every day", open24x7: true})));
});

test("owner can still save a hotline without the new fields", async () => {
  await assertSucceeds(setDoc(newRef(), hotline()));
});

test("open24x7 must be a boolean", async () => {
  await assertFails(setDoc(newRef(), hotline({open24x7: "yes"})));
});

test("hoursNote must be text of at most 200 characters", async () => {
  await assertSucceeds(setDoc(newRef(), hotline({hoursNote: "x".repeat(200)})));
  await assertFails(setDoc(newRef(), hotline({hoursNote: "x".repeat(201)})));
  await assertFails(setDoc(newRef(), hotline({hoursNote: 24})));
});

test("an older hotline can be edited, with or without the new fields", async () => {
  const ref = doc(ownerDb(), "users", UID, "supportHotlines", OLD_ID);
  await assertSucceeds(updateDoc(ref, {notes: "Edited", updatedAt: serverTimestamp()}));
  await assertSucceeds(updateDoc(ref, {open24x7: true, hoursNote: "", updatedAt: serverTimestamp()}));
});

test("other fields are still rejected", async () => {
  await assertFails(setDoc(newRef(), hotline({open24x7: true, extra: "x"})));
});

test("another user cannot write the owner's hotlines", async () => {
  await assertFails(setDoc(newRef(ownerDb("mallory")), hotline({open24x7: true})));
});
