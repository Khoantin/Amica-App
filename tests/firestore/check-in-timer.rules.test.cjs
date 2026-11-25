// checkInTimers/{uid}: only its owner can get it. Nobody can list or write
// them; Cloud Functions (Admin SDK) do that.
//
// Run through the emulator, for example:
//   firebase emulators:exec --config firebase.rules-test.json --only firestore \
//     "node --test tests/firestore/check-in-timer.rules.test.cjs"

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
  query,
  where,
  getDoc,
  getDocs,
  setDoc,
  updateDoc,
  deleteDoc,
} = require("firebase/firestore");

let environment;

const OWNER = "owner";
// A linked emergency contact, the owner's support worker, an admin and a stranger.
const OTHERS = ["contact", "support", "admin", "stranger"];
const when = new Date("2026-06-01");
const timer = {timerId: "t1", state: "active", startedAt: when, endsAt: when, nextActionAt: when,
  updatedAt: when, note: "walking home",
  location: {latitude: 53.5, longitude: -113.5, accuracyMeters: 10, capturedAtMillis: 1}};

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
    for (const uid of [OWNER, ...OTHERS]) {
      const role = ["admin", "support"].includes(uid) ? uid : "user";
      await setDoc(doc(db, "users", uid), {role, accountStatus: "active"});
    }
    await setDoc(doc(db, "users", OWNER, "trustedContacts", "c1"),
      {name: "Contact", linkedUserId: "contact", emergencyContact: true, emergencyInAppOptIn: true, accessGiven: true});
    await setDoc(doc(db, "supportLinks", "owner_support"),
      {userId: OWNER, supportId: "support", status: "accepted", createdAt: when});
    await setDoc(doc(db, "checkInTimers", OWNER), timer);
  });
});

after(async () => {
  if (environment) await environment.cleanup();
});

const dbFor = (uid) => (uid ? environment.authenticatedContext(uid) : environment.unauthenticatedContext()).firestore();

test("the owner can get their timer", async () => {
  const snapshot = await assertSucceeds(getDoc(doc(dbFor(OWNER), "checkInTimers", OWNER)));
  if (snapshot.get("note") !== "walking home") throw new Error("The timer wasn't returned.");
});

test("an owner without a timer can check that", async () => {
  const snapshot = await assertSucceeds(getDoc(doc(dbFor("stranger"), "checkInTimers", "stranger")));
  if (snapshot.exists()) throw new Error("Expected no timer.");
});

for (const uid of [...OTHERS, null]) {
  test(`${uid ?? "a signed-out user"} can't read someone else's timer`, async () => {
    await assertFails(getDoc(doc(dbFor(uid), "checkInTimers", OWNER)));
  });
}

for (const uid of [OWNER, ...OTHERS, null]) {
  test(`${uid ?? "a signed-out user"} can't list timers`, async () => {
    const db = dbFor(uid);
    await assertFails(getDocs(collection(db, "checkInTimers")));
    await assertFails(getDocs(query(collection(db, "checkInTimers"), where("timerId", "==", "t1"))));
    await assertFails(getDocs(collectionGroup(db, "checkInTimers")));
  });

  test(`${uid ?? "a signed-out user"} can't write timers`, async () => {
    const db = dbFor(uid);
    const ref = doc(db, "checkInTimers", OWNER);
    await assertFails(setDoc(ref, timer));
    await assertFails(setDoc(ref, {note: "changed"}, {merge: true}));
    await assertFails(updateDoc(ref, {state: "checked_in"}));
    await assertFails(updateDoc(ref, {endsAt: new Date("2030-01-01")}));
    await assertFails(deleteDoc(ref));
    if (uid) await assertFails(setDoc(doc(db, "checkInTimers", `${uid}-new`), timer));
    if (uid && uid !== OWNER) await assertFails(setDoc(doc(db, "checkInTimers", uid), timer));
  });
}

test("nothing under a timer is readable or writable", async () => {
  const ref = doc(dbFor(OWNER), "checkInTimers", OWNER, "history", "h1");
  await assertFails(getDoc(ref));
  await assertFails(setDoc(ref, {at: when}));
});
