const {HttpsError} = require("firebase-functions/v2/https");
const {getFirestore, FieldValue, Timestamp} = require("firebase-admin/firestore");

// Shared by every alert the backend creates, whatever started it.

function validDocumentId(value) {
  return typeof value === "string" && value.length > 0 &&
    Buffer.byteLength(value, "utf8") <= 1500 &&
    !value.includes("/") && value !== "." && value !== "..";
}

function parseLocation(value) {
  if (value === undefined || value === null) return null;
  const fields = ["latitude", "longitude", "accuracyMeters", "capturedAtMillis"];
  if (typeof value !== "object" || Array.isArray(value) ||
      Object.keys(value).length !== fields.length ||
      !fields.every((key) => Object.hasOwn(value, key) &&
        typeof value[key] === "number" && Number.isFinite(value[key])) ||
      value.latitude < -90 || value.latitude > 90 ||
      value.longitude < -180 || value.longitude > 180 ||
      value.accuracyMeters < 0 || value.accuracyMeters > 100000 ||
      !Number.isSafeInteger(value.capturedAtMillis) || value.capturedAtMillis <= 0) {
    throw new HttpsError("invalid-argument", "Invalid location snapshot.");
  }
  // Canonical property order makes retry comparisons independent of input order.
  return Object.fromEntries(fields.map((key) => [key, value[key]]));
}

// The only thing about the sender a recipient sees besides the message.
function senderNameFrom(value) {
  if (typeof value !== "string") return "";
  // Count code points so a name never ends in half an emoji.
  return Array.from(value.trim()).slice(0, 80).join("").trim();
}

// Shown to recipients of an alert sent with the duress passcode. The app texts the same
// lead (DuressLogic.LEAD); keep the two the same.
const DURESS_LEAD = "Sent with a duress code. They may be with someone. Don't reply or call in a way " +
  "that could reveal this alert. Consider calling for help instead of calling them.";
const MESSAGE_MAX = 1000;

/** lead + newline + body, the body shortened by code points so the whole fits in 1000 characters. */
function withLead(lead, body) {
  const kept = Array.from(body);
  let length = lead.length + 1 + body.length;
  while (kept.length > 0 && length > MESSAGE_MAX) length -= kept.pop().length;
  return `${lead}
${kept.join("")}`.trim();
}

/** Between an alert, its first reminder and its second (see emergencyReminders.js). */
function reminderStepMillis(testReminders) {
  return (testReminders ? 1 : 5) * 60 * 1000;
}

/**
 * Creates the event, each recipient's inbox record and their delivery
 * timeline. Every read in the transaction must come first. create() makes a
 * second event with the same id impossible.
 */
function createAlert(transaction, {eventId, uid, owner, recipientUids, contactIds, trigger,
  message, customMessage, location, testReminders = false, emailContactIds = []}) {
  const db = getFirestore();
  const eventRef = db.collection("emergencyEvents").doc(eventId);
  const timestamp = FieldValue.serverTimestamp();
  const recipients = [...recipientUids].sort();
  const optionalLocation = location ? {location} : {};
  const senderName = senderNameFrom(owner.get("displayName"));
  transaction.create(eventRef, {
    ownerId: uid, recipientIds: recipients, selectedContactIds: contactIds,
    triggerType: trigger, status: "active", message, customMessage,
    startedAt: timestamp, updatedAt: timestamp, ...optionalLocation,
    nextReminderAt: Timestamp.fromMillis(Date.now() + reminderStepMillis(testReminders)),
    ...(testReminders ? {testReminders: true} : {}),
    // Contact ids only; the addresses are kept server-only in emailAlerts.
    ...(emailContactIds.length ? {emailContactIds} : {}),
  });
  for (const recipientUid of recipients) {
    const notificationRef = db.collection("users").doc(recipientUid)
      .collection("emergencyNotifications").doc(eventId);
    transaction.create(notificationRef, {
      // type is the inbox record's kind, the same for every trigger.
      eventId, senderUid: uid, senderName, type: "emergency_button", message,
      createdAt: timestamp, read: false, ...optionalLocation,
    });
    // Per-recipient delivery timeline, written only by the backend.
    transaction.create(eventRef.collection("recipients").doc(recipientUid), {
      recipientUid, deliveredAt: timestamp, pushStatus: null, pushedAt: null,
      seenAt: null, response: null, respondedAt: null, updatedAt: timestamp,
    });
  }
  return recipients;
}

module.exports = {validDocumentId, parseLocation, createAlert, reminderStepMillis, DURESS_LEAD, withLead, senderNameFrom};
