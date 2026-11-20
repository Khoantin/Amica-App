const {getFirestore, FieldValue} = require("firebase-admin/firestore");
const {getMessaging} = require("firebase-admin/messaging");
const logger = require("firebase-functions/logger");

// Tokens FCM reports as permanently unusable. Their device docs are removed.
const DEAD_TOKEN_CODES = new Set([
  "messaging/registration-token-not-registered",
  "messaging/invalid-registration-token",
]);

/**
 * Best-effort, disguise-safe push to every device of every recipient.
 * The payload is data-only and holds just {type}: no event id, uid, name,
 * message or location. Never throws. Records the outcome on each
 * recipient's emergencyNotifications/{eventId} doc for the delivery timeline.
 */
async function pushToRecipients({recipients, eventId, type, statusField, timeField}) {
  const db = getFirestore();

  await Promise.all(recipients.map(async (uid) => {
    const user = db.collection("users").doc(uid);
    let status = "failed";

    try {
      const devices = await user.collection("devices").get();
      const targets = devices.docs
        .map((doc) => ({ref: doc.ref, token: doc.get("token")}))
        .filter((device) => typeof device.token === "string" && device.token.length > 0);

      if (targets.length === 0) {
        status = "no_device";
      } else {
        const response = await getMessaging().sendEachForMulticast({
          tokens: targets.map((device) => device.token),
          data: {type},
          android: {priority: "high"},
        });
        status = response.successCount > 0 ? "sent" : "failed";

        await Promise.all(response.responses.map((result, index) =>
          !result.success && DEAD_TOKEN_CODES.has(result.error?.code) ?
            targets[index].ref.delete() : null
        ));
      }
    } catch (error) {
      logger.error("Emergency push failed.", {code: String(error?.code || "unknown")});
    }

    try {
      await user.collection("emergencyNotifications").doc(eventId).update({
        [statusField]: status,
        [timeField]: FieldValue.serverTimestamp(),
      });
    } catch (error) {
      logger.error("Recording push status failed.", {code: String(error?.code || "unknown")});
    }
  }));
}

module.exports = {pushToRecipients};
