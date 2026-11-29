const {onCall, HttpsError} = require("firebase-functions/v2/https");
const {getFirestore, FieldValue, Timestamp} = require("firebase-admin/firestore");
const logger = require("firebase-functions/logger");
const {randomUUID} = require("node:crypto");
const {validDocumentId} = require("./emergencyEvents");

// Live location: one doc per sharer, locationShares/{uid}, which exists only
// while sharing. Only this function creates it, so the server picks the
// recipients. The owner's app writes positions, adds time and deletes it;
// the sweep deletes it when it expires or goes quiet.

const MINUTE = 60 * 1000;
// null means until stopped.
const DURATIONS = new Set([15, 60, 240]);
const MAX_CONTACTS = 10;
// No update for this long: the phone is off or the app was killed.
const STALE = 15 * MINUTE;
const SWEEP_LIMIT = 100;

const options = {region: "us-central1", maxInstances: 3, timeoutSeconds: 60, memory: "256MiB"};

// reason tells the app what to say.
function refused(reason, message, contactId) {
  return new HttpsError("failed-precondition", message, contactId ? {reason, contactId} : {reason});
}

function finite(value, min, max) {
  return typeof value === "number" && Number.isFinite(value) && value >= min && value <= max;
}

/** The first position, if the app had one. The same shape the app writes later. */
function parseFix(value) {
  if (value === undefined || value === null) return null;
  const keys = ["lat", "lng", "accuracyM", "speedMps", "bearingDeg", "fixAtMillis"];
  if (typeof value !== "object" || Array.isArray(value) || Object.keys(value).some((key) => !keys.includes(key)) ||
      !finite(value.lat, -90, 90) || !finite(value.lng, -180, 180) || !finite(value.accuracyM, 0, 100000) ||
      !(value.speedMps === undefined || value.speedMps === null || finite(value.speedMps, 0, 150)) ||
      !(value.bearingDeg === undefined || value.bearingDeg === null || finite(value.bearingDeg, 0, 360)) ||
      !Number.isSafeInteger(value.fixAtMillis) || value.fixAtMillis <= 0) {
    throw new HttpsError("invalid-argument", "Invalid location.");
  }
  return {lat: value.lat, lng: value.lng, accuracyM: value.accuracyM, speedMps: value.speedMps ?? null,
    bearingDeg: value.bearingDeg ?? null, fixAt: Timestamp.fromMillis(value.fixAtMillis)};
}

function nameFrom(value) {
  if (typeof value !== "string") return "";
  return Array.from(value.trim()).slice(0, 80).join("").trim();
}

// Starting again replaces the current share, with a new shareId.
exports.startLocationShare = onCall(options, async (request) => {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Please sign in to share your location.");
  }
  const uid = request.auth.uid;
  const input = request.data;
  if (!input || typeof input !== "object" || Array.isArray(input) ||
      Object.keys(input).some((key) => !["contactIds", "durationMinutes", "location"].includes(key))) {
    throw new HttpsError("invalid-argument", "Invalid sharing request.");
  }
  if (!Array.isArray(input.contactIds) || input.contactIds.length < 1 ||
      input.contactIds.length > MAX_CONTACTS || !input.contactIds.every(validDocumentId)) {
    throw new HttpsError("invalid-argument", "Choose between 1 and 10 contacts.");
  }
  const minutes = input.durationMinutes ?? null;
  if (minutes !== null && !DURATIONS.has(minutes)) {
    throw new HttpsError("invalid-argument", "Choose 15 minutes, 1 hour, 4 hours or until you stop.");
  }
  const contactIds = [...new Set(input.contactIds)].sort();
  const fix = parseFix(input.location);
  const db = getFirestore();
  const ownerRef = db.collection("users").doc(uid);
  const shareRef = db.collection("locationShares").doc(uid);

  try {
    return await db.runTransaction(async (transaction) => {
      const owner = await transaction.get(ownerRef);
      if (!owner.exists || owner.get("accountStatus") !== "active") {
        throw new HttpsError("permission-denied", "An active account is required.");
      }
      const recipients = new Set();
      for (const contactId of contactIds) {
        const contact = await transaction.get(ownerRef.collection("trustedContacts").doc(contactId));
        const linkedUid = contact.get("linkedUserId");
        if (!contact.exists || !validDocumentId(linkedUid) || linkedUid === uid) {
          throw refused("not_linked", "A selected contact isn't linked to an app account.", contactId);
        }
        const recipient = await transaction.get(db.collection("users").doc(linkedUid));
        if (!recipient.exists || recipient.get("accountStatus") !== "active") {
          throw refused("recipient_inactive", "A selected contact's account isn't active.", contactId);
        }
        recipients.add(linkedUid);
      }
      const now = Date.now();
      if (fix && fix.fixAt.toMillis() > now + MINUTE) {
        throw new HttpsError("invalid-argument", "The location time is in the future. Check the device clock.");
      }
      const shareId = randomUUID();
      const expiresAt = minutes === null ? null : Timestamp.fromMillis(now + minutes * MINUTE);
      transaction.set(shareRef, {
        ownerId: uid, ownerDisplayName: nameFrom(owner.get("displayName")) || "Someone",
        shareId, recipientIds: [...recipients].sort(), selectedContactIds: contactIds, active: true,
        startedAt: FieldValue.serverTimestamp(), updatedAt: FieldValue.serverTimestamp(), expiresAt,
        ...(fix ?? {}), trail: [],
      });
      return {shareId, startedAtMillis: now, expiresAtMillis: expiresAt ? expiresAt.toMillis() : null,
        recipientCount: recipients.size};
    });
  } catch (error) {
    if (error instanceof HttpsError) throw error;
    logger.error("Starting a location share failed.", {code: String(error?.code || "unknown")});
    throw new HttpsError("internal", "Could not start sharing. Please try again.");
  }
});

/** Deletes [doc]'s share if it's still due: read again, so a share restarted meanwhile stays. */
async function endIfDue(ref, shareId, now) {
  await getFirestore().runTransaction(async (transaction) => {
    const current = await transaction.get(ref);
    if (!current.exists || current.get("shareId") !== shareId) return;
    const expiresAt = current.get("expiresAt");
    const updatedAt = current.get("updatedAt");
    const expired = expiresAt && expiresAt.toMillis() <= now;
    const stale = updatedAt && updatedAt.toMillis() <= now - STALE;
    if (expired || stale) transaction.delete(ref);
  });
}

/**
 * Called every minute by sweepCheckInTimers. Ends shares that have expired or
 * have had no update for 15 minutes, deleting everything in them.
 */
async function sweepLocationShares() {
  const now = Date.now();
  const shares = getFirestore().collection("locationShares");
  const [expired, stale] = await Promise.all([
    shares.where("expiresAt", "<=", Timestamp.fromMillis(now)).orderBy("expiresAt").limit(SWEEP_LIMIT).get(),
    shares.where("updatedAt", "<=", Timestamp.fromMillis(now - STALE)).orderBy("updatedAt").limit(SWEEP_LIMIT).get(),
  ]);
  const due = new Map();
  for (const doc of [...expired.docs, ...stale.docs]) due.set(doc.id, doc);
  // One share's failure never stops the others; the next sweep tries it again.
  await Promise.all([...due.values()].map((doc) => endIfDue(doc.ref, doc.get("shareId"), now).catch((error) =>
    logger.error("Location share sweep failed.", {code: String(error?.code || "unknown")}))));
  return due.size;
}

module.exports = {startLocationShare: exports.startLocationShare, sweepLocationShares, STALE};
