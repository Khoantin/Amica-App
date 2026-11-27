const {onCall, HttpsError} = require("firebase-functions/v2/https");
const {getFirestore, FieldValue} = require("firebase-admin/firestore");
const logger = require("firebase-functions/logger");

const RESPONSES = new Set(["seen", "calling", "on_my_way", "cant_help"]);
const RATE_LIMIT = 30;
// Someone is acting on the alert, so its reminders stop for good.
const HELPING = new Set(["calling", "on_my_way"]);

function validDocumentId(value) {
  return typeof value === "string" && value.length > 0 &&
    Buffer.byteLength(value, "utf8") <= 1500 &&
    !value.includes("/") && value !== "." && value !== "..";
}

/**
 * A recipient tells the sender they've seen the alert or how they're
 * responding. Writes emergencyEvents/{eventId}/recipients/{caller}, and stops
 * the alert's reminders if they're helping.
 * "seen" records seenAt once; other responses replace the previous one
 * (latest wins) and also record seenAt if it's missing.
 */
exports.respondToEmergencyAlert = onCall(
  {region: "us-central1", maxInstances: 3, timeoutSeconds: 30, memory: "256MiB"},
  async (request) => {
    if (!request.auth) {
      throw new HttpsError("unauthenticated", "Please sign in to respond.");
    }
    const input = request.data;
    if (!input || typeof input !== "object" || Array.isArray(input) ||
        Object.keys(input).some((key) => key !== "eventId" && key !== "response") ||
        !validDocumentId(input.eventId) || !RESPONSES.has(input.response)) {
      throw new HttpsError("invalid-argument", "Invalid response.");
    }
    const uid = request.auth.uid;
    const {eventId, response} = input;
    const db = getFirestore();
    const eventRef = db.collection("emergencyEvents").doc(eventId);
    const timelineRef = eventRef.collection("recipients").doc(uid);
    // Server-only: no rule matches this subcollection, so the final deny applies.
    const limitRef = eventRef.collection("responseLimits").doc(uid);

    try {
      return await db.runTransaction(async (transaction) => {
        const [event, profile, limit, timeline] = await Promise.all([
          transaction.get(eventRef),
          transaction.get(db.collection("users").doc(uid)),
          transaction.get(limitRef),
          transaction.get(timelineRef),
        ]);

        // Same answer whether the event is missing or just not theirs.
        const recipients = event.exists ? event.get("recipientIds") : null;
        if (!Array.isArray(recipients) || !recipients.includes(uid)) {
          throw new HttpsError("not-found", "This alert isn't available.");
        }
        if (!profile.exists || profile.get("accountStatus") !== "active") {
          throw new HttpsError("permission-denied", "An active account is required.");
        }
        const status = event.get("status");
        if (status === "cancelled") return {cancelled: true};
        if (status !== "active") {
          throw new HttpsError("failed-precondition", "This alert is no longer active.");
        }

        const count = limit.exists ? limit.get("count") : 0;
        if (!Number.isInteger(count) || count < 0 || count >= RATE_LIMIT) {
          throw new HttpsError("resource-exhausted", "Too many responses to this alert.");
        }
        transaction.set(limitRef, {count: count + 1});
        // Here, not only in the sweep: the response may change before it runs.
        if (HELPING.has(response) && event.get("nextReminderAt")) {
          transaction.update(eventRef, {nextReminderAt: FieldValue.delete()});
        }

        const now = FieldValue.serverTimestamp();
        const hasSeen = timeline.exists && timeline.get("seenAt") != null;
        const changes = {};
        if (!hasSeen) changes.seenAt = now;
        if (response !== "seen") {
          changes.response = response;
          changes.respondedAt = now;
        }
        if (Object.keys(changes).length > 0) {
          // Merge also creates the doc for an event made before the timeline existed.
          transaction.set(timelineRef, {recipientUid: uid, ...changes, updatedAt: now}, {merge: true});
        }
        return {cancelled: false};
      });
    } catch (error) {
      if (error instanceof HttpsError) throw error;
      logger.error("Emergency response failed.", {code: String(error?.code || "unknown")});
      throw new HttpsError("internal", "Could not save your response. Please try again.");
    }
  }
);
