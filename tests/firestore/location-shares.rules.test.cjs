// locationShares/{uid}: live location. Only startLocationShare (Admin SDK)
// creates one. The owner writes positions, adds time and deletes it; the
// people they shared with read it; nobody else, admins included.
//
// Run through the emulator, for example:
//   firebase emulators:exec --project demo-deals-rules --config firebase.rules-test.json --only firestore \
//     "node --test tests/firestore/location-shares.rules.test.cjs"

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
  query,
  where,
  getDoc,
  getDocs,
  setDoc,
  updateDoc,
  deleteDoc,
  serverTimestamp,
  Timestamp,
} = require("firebase/firestore");

let environment;

const OWNER = "owner";
const CONTACT = "contact";
// Someone not shared with, the owner's support worker and an admin.
const OTHERS = ["stranger", "support", "admin"];
const SHARE_ID = "11111111-1111-4111-8111-111111111111";
const hoursFromNow = (hours) => Timestamp.fromMillis(Date.now() + hours * 60 * 60 * 1000);

function share(extra = {}) {
  return {ownerId: OWNER, ownerDisplayName: "Owner", shareId: SHARE_ID, recipientIds: [CONTACT],
    selectedContactIds: ["c1"], active: true, startedAt: Timestamp.now(), updatedAt: Timestamp.now(),
    expiresAt: hoursFromNow(1), trail: [], ...extra};
}

/** Everything a position update writes. */
function position(extra = {}) {
  return {shareId: SHARE_ID, lat: 53.5461, lng: -113.4938, accuracyM: 12, speedMps: 1.4, bearingDeg: 90,
    fixAt: Timestamp.now(), updatedAt: serverTimestamp(), batteryPct: 80, charging: false, batteryLow: false,
    trail: [{lat: 53.5461, lng: -113.4938, t: Date.now()}], ...extra};
}

async function seed(data) {
  await environment.withSecurityRulesDisabled(async (context) => {
    await setDoc(doc(context.firestore(), "locationShares", OWNER), data);
  });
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
  await environment.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    for (const uid of [OWNER, CONTACT, ...OTHERS]) {
      const role = ["admin", "support"].includes(uid) ? uid : "user";
      await setDoc(doc(db, "users", uid), {role, accountStatus: "active"});
    }
    await setDoc(doc(db, "users", OWNER, "trustedContacts", "c1"), {name: "Contact", linkedUserId: CONTACT});
    await setDoc(doc(db, "supportLinks", "owner_support"),
      {userId: OWNER, supportId: "support", status: "accepted", createdAt: Timestamp.now()});
  });
  await seed(share());
});

after(async () => {
  if (environment) await environment.cleanup();
});

const dbFor = (uid) => (uid ? environment.authenticatedContext(uid) : environment.unauthenticatedContext()).firestore();
const shareRef = (uid) => doc(dbFor(uid), "locationShares", OWNER);

// ---------------- reading ----------------

test("the owner and the people they shared with can read the share", async () => {
  await assertSucceeds(getDoc(shareRef(OWNER)));
  await assertSucceeds(getDoc(shareRef(CONTACT)));
  await assertSucceeds(getDocs(query(collection(dbFor(CONTACT), "locationShares"),
    where("recipientIds", "array-contains", CONTACT))));
});

for (const uid of [...OTHERS, null]) {
  test(`${uid ?? "a signed-out user"} can't read the share or list shares`, async () => {
    await assertFails(getDoc(shareRef(uid)));
    await assertFails(getDocs(collection(dbFor(uid), "locationShares")));
    await assertFails(getDocs(query(collection(dbFor(uid), "locationShares"), where("ownerId", "==", OWNER))));
  });
}

test("nobody can read a share after it ends, because nothing is left", async () => {
  await assertSucceeds(deleteDoc(shareRef(OWNER)));
  for (const uid of [OWNER, CONTACT]) {
    const snapshot = await getDoc(shareRef(uid)).catch(() => null);
    if (snapshot && snapshot.exists()) throw new Error(`${uid} still read the share.`);
  }
  const listed = await assertSucceeds(getDocs(query(collection(dbFor(CONTACT), "locationShares"),
    where("recipientIds", "array-contains", CONTACT))));
  if (!listed.empty) throw new Error("The ended share was still listed.");
});

// ---------------- creating ----------------

for (const uid of [OWNER, CONTACT, ...OTHERS]) {
  test(`${uid} can't create a share, even their own`, async () => {
    await assertFails(setDoc(doc(dbFor(uid), "locationShares", uid), {...share(), ownerId: uid}));
  });
}

test("the owner can't start sharing by writing over the ended share", async () => {
  await assertSucceeds(deleteDoc(shareRef(OWNER)));
  await assertFails(setDoc(shareRef(OWNER), share()));
});

// ---------------- positions ----------------

test("the owner can write a full position", async () => {
  await assertSucceeds(updateDoc(shareRef(OWNER), position()));
});

test("a position without speed, bearing or battery level is fine", async () => {
  await assertSucceeds(updateDoc(shareRef(OWNER), position({speedMps: null, bearingDeg: null, batteryPct: null})));
});

test("the final low-battery update is a position like any other", async () => {
  await assertSucceeds(updateDoc(shareRef(OWNER), position({batteryPct: 4, batteryLow: true})));
});

for (const uid of [CONTACT, ...OTHERS]) {
  test(`${uid} can't write positions, add time or end the share`, async () => {
    await assertFails(updateDoc(shareRef(uid), position()));
    await assertFails(updateDoc(shareRef(uid), {expiresAt: hoursFromNow(2), updatedAt: serverTimestamp()}));
    await assertFails(deleteDoc(shareRef(uid)));
  });
}

test("the owner can't change who sees it, or anything the server set", async () => {
  for (const change of [{recipientIds: [CONTACT, "stranger"]}, {selectedContactIds: []}, {ownerId: "stranger"},
    {ownerDisplayName: "Someone else"}, {startedAt: Timestamp.now()}, {active: false}, {shareId: "other"}]) {
    await assertFails(updateDoc(shareRef(OWNER), position(change)));
  }
});

test("a write from an earlier share is refused", async () => {
  await assertFails(updateDoc(shareRef(OWNER), position({shareId: "22222222-2222-4222-8222-222222222222"})));
});

test("positions must be real values, timed by the server", async () => {
  for (const bad of [{lat: 91}, {lng: 181}, {lat: "53"}, {accuracyM: -1}, {speedMps: 151}, {bearingDeg: 361},
    {fixAt: hoursFromNow(1)}, {fixAt: 5}, {batteryPct: 101}, {batteryPct: 50.5}, {charging: "no"},
    {batteryLow: null}, {updatedAt: Timestamp.now()},
    {trail: Array.from({length: 101}, (_, i) => ({lat: 53, lng: -113, t: i}))}]) {
    await assertFails(updateDoc(shareRef(OWNER), position(bad)));
  }
});

test("no positions are accepted once it has expired", async () => {
  await seed(share({expiresAt: Timestamp.fromMillis(Date.now() - 1000)}));
  await assertFails(updateDoc(shareRef(OWNER), position()));
});

test("a share until stopped keeps taking positions", async () => {
  await seed(share({expiresAt: null}));
  await assertSucceeds(updateDoc(shareRef(OWNER), position()));
});

// ---------------- adding time ----------------

test("the owner can add time, up to 4 hours ahead", async () => {
  await assertSucceeds(updateDoc(shareRef(OWNER), {expiresAt: hoursFromNow(3.9), updatedAt: serverTimestamp()}));
});

test("adding time can't go past 4 hours, shorten it, or come after the end", async () => {
  await assertFails(updateDoc(shareRef(OWNER), {expiresAt: hoursFromNow(4.1), updatedAt: serverTimestamp()}));
  await assertFails(updateDoc(shareRef(OWNER), {expiresAt: hoursFromNow(0.5), updatedAt: serverTimestamp()}));
  await assertFails(updateDoc(shareRef(OWNER), {expiresAt: hoursFromNow(2), updatedAt: Timestamp.now()}));
  await assertFails(updateDoc(shareRef(OWNER), {expiresAt: hoursFromNow(2), updatedAt: serverTimestamp(),
    recipientIds: ["stranger"]}));
  await seed(share({expiresAt: Timestamp.fromMillis(Date.now() - 1000)}));
  await assertFails(updateDoc(shareRef(OWNER), {expiresAt: hoursFromNow(1), updatedAt: serverTimestamp()}));
});

test("a share until stopped can't be given an end by adding time", async () => {
  await seed(share({expiresAt: null}));
  await assertFails(updateDoc(shareRef(OWNER), {expiresAt: hoursFromNow(1), updatedAt: serverTimestamp()}));
});

// ---------------- ending ----------------

test("only the owner can end the share, and it's gone", async () => {
  await assertFails(deleteDoc(shareRef(CONTACT)));
  await assertSucceeds(deleteDoc(shareRef(OWNER)));
  await environment.withSecurityRulesDisabled(async (context) => {
    const snapshot = await getDoc(doc(context.firestore(), "locationShares", OWNER));
    if (snapshot.exists()) throw new Error("The share is still stored.");
  });
});
