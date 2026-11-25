// Push device tokens: users/{uid}/devices/{deviceId} is owner-only, with
// exactly token, platform ("android") and updatedAt (request.time).
// Emergency notifications: the owner can still change only `read`; the
// push delivery fields are backend-only.
//
// Run through the emulator, for example:
//   firebase emulators:exec --config firebase.rules-test.json --only firestore \
//     "node --test tests/firestore/push-devices.rules.test.cjs"

const {test, before, beforeEach, after} = require("node:test");
const fs = require("node:fs");
const path = require("node:path");

const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");

const {
  doc,
  collection,
  collectionGroup,
  getDoc,
  getDocs,
  setDoc,
  updateDoc,
  deleteDoc,
  serverTimestamp,
} = require("firebase/firestore");

let environment;

const OWNER = "owner";
const OTHER = "other";
const ADMIN = "admin";
const DEVICE = `users/${OWNER}/devices/install-1`;
const NOTICE = `users/${OWNER}/emergencyNotifications/sender_req`;

const device = (overrides = {}) => ({
  token: "fcm-token-abc",
  platform: "android",
  updatedAt: serverTimestamp(),
  ...overrides,
});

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
    await setDoc(doc(db, "users", OWNER), {role: "user", accountStatus: "active"});
    await setDoc(doc(db, "users", OTHER), {role: "user", accountStatus: "active"});
    await setDoc(doc(db, "users", ADMIN), {role: "admin", accountStatus: "active"});
    await setDoc(doc(db, DEVICE), {token: "existing", platform: "android", updatedAt: new Date()});
    await setDoc(doc(db, NOTICE), {eventId: "sender_req", senderUid: "sender", type: "emergency_button",
      message: "Help", createdAt: new Date(), read: false, pushStatus: "sent", pushedAt: new Date()});
  });
});

after(async () => {
  if (environment) await environment.cleanup();
});

const dbFor = (uid) => uid === null ?
  environment.unauthenticatedContext().firestore() :
  environment.authenticatedContext(uid).firestore();

// -----------------------------------------------------------------
// Devices: owner
// -----------------------------------------------------------------

test("owner can register, refresh, read, list and delete a device", async () => {
  const db = dbFor(OWNER);
  await assertSucceeds(setDoc(doc(db, `users/${OWNER}/devices/install-2`), device()));
  await assertSucceeds(setDoc(doc(db, DEVICE), device({token: "rotated"})));
  await assertSucceeds(getDoc(doc(db, DEVICE)));
  await assertSucceeds(getDocs(collection(db, "users", OWNER, "devices")));
  await assertSucceeds(deleteDoc(doc(db, DEVICE)));
});

test("device docs need exactly token, platform and updatedAt", async () => {
  const db = dbFor(OWNER);
  const ref = doc(db, `users/${OWNER}/devices/install-3`);
  await assertFails(setDoc(ref, {token: "t", platform: "android"}));
  await assertFails(setDoc(ref, {token: "t", updatedAt: serverTimestamp()}));
  await assertFails(setDoc(ref, device({uid: OWNER})));
  await assertFails(setDoc(ref, device({eventId: "x"})));
});

test("device field values are validated", async () => {
  const db = dbFor(OWNER);
  const ref = doc(db, `users/${OWNER}/devices/install-4`);
  await assertFails(setDoc(ref, device({platform: "ios"})));
  await assertFails(setDoc(ref, device({token: ""})));
  await assertFails(setDoc(ref, device({token: 42})));
  await assertFails(setDoc(ref, device({token: "x".repeat(4097)})));
  await assertSucceeds(setDoc(ref, device({token: "x".repeat(4096)})));
  await assertFails(setDoc(ref, device({updatedAt: new Date("2020-01-01")})));
  await assertFails(updateDoc(doc(db, DEVICE), {token: "only-token"}));
});

test("an overlong device id is rejected", async () => {
  await assertFails(setDoc(doc(dbFor(OWNER), `users/${OWNER}/devices/${"d".repeat(129)}`), device()));
});

// -----------------------------------------------------------------
// Devices: everyone else
// -----------------------------------------------------------------

for (const [label, uid] of [["another user", OTHER], ["an active admin", ADMIN], ["a signed-out client", null]]) {
  test(`${label} can't read or write someone's devices`, async () => {
    const db = dbFor(uid);
    await assertFails(getDoc(doc(db, DEVICE)));
    await assertFails(getDocs(collection(db, "users", OWNER, "devices")));
    await assertFails(getDocs(collectionGroup(db, "devices")));
    await assertFails(setDoc(doc(db, `users/${OWNER}/devices/planted`), device()));
    await assertFails(setDoc(doc(db, DEVICE), device({token: "hijacked"})));
    await assertFails(deleteDoc(doc(db, DEVICE)));
  });
}

// -----------------------------------------------------------------
// Emergency notifications: push fields are backend-only
// -----------------------------------------------------------------

test("owner can still mark a notification read", async () => {
  await assertSucceeds(updateDoc(doc(dbFor(OWNER), NOTICE), {read: true}));
});

test("owner can't write the push delivery fields", async () => {
  const db = dbFor(OWNER);
  await assertFails(updateDoc(doc(db, NOTICE), {pushStatus: "failed"}));
  await assertFails(updateDoc(doc(db, NOTICE), {pushedAt: new Date()}));
  await assertFails(updateDoc(doc(db, NOTICE), {read: true, pushStatus: "no_device"}));
  await assertFails(updateDoc(doc(db, NOTICE), {cancelPushStatus: "sent"}));
  await assertFails(updateDoc(doc(db, NOTICE), {cancelPushedAt: new Date()}));
});

test("other users can't read or change someone's notification", async () => {
  const db = dbFor(OTHER);
  await assertFails(getDoc(doc(db, NOTICE)));
  await assertFails(updateDoc(doc(db, NOTICE), {read: true}));
});
