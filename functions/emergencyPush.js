const {getFirestore, FieldValue} = require("firebase-admin/firestore");
const {getMessaging} = require("firebase-admin/messaging");
const logger = require("firebase-functions/logger");

// Tokens FCM reports as permanently unusable. Their device docs are removed.
const DEAD_TOKEN_CODES = new Set([
  "messaging/registration-token-not-registered",
  "messaging/invalid-registration-token",
]);

// Matches the roles the app can sign in as (roleHome).
const VALID_ROLES = new Set(["user", "support", "admin"]);

/**
 * Best-effort, disguise-safe push to every device of one user. The payload is
 * data-only and holds just {type}: no event id, uid, name, message or
 * location. A user whose profile isn't an active, known role is skipped
 * ("inactive"). Never throws.
 */
async function sendToUser(user, type) {
  let status = "failed";

  try {
    // A suspended, disabled or broken account gets no push, even if a
    // device doc survived the status change.
    const profile = await user.get();
    const active = profile.exists && VALID_ROLES.has(profile.get("role")) &&
      profile.get("accountStatus") === "active";
    const targets = !active ? [] : (await user.collection("devices").get()).docs
      .map((doc) => ({ref: doc.ref, token: doc.get("token")}))
      .filter((device) => typeof device.token === "string" && device.token.length > 0);

    if (!active) {
      status = "inactive";
    } else if (targets.length === 0) {
      status = "no_device";
    } else {
      const response = await getMessaging().sendEachForMulticast({
        tokens: targets.map((device) => device.token),
        data: {type},
        android: {priority: "high"},
      });
      status = response.successCount > 0 ? "sent" : "failed";

      // Only FCM's reason is logged, never the token, uid or event id.
      response.responses.forEach((result, index) => {
        if (result.success) return;
        const message = String(result.error?.message || "").split(targets[index].token).join("[token]");
        logger.warn("Emergency push token rejected.", {code: String(result.error?.code || "unknown"), message});
      });

      await Promise.all(response.responses.map((result, index) =>
        !result.success && DEAD_TOKEN_CODES.has(result.error?.code) ?
          targets[index].ref.delete() : null
      ));
    }
  } catch (error) {
    logger.error("Emergency push failed.", {code: String(error?.code || "unknown")});
  }

  return status;
}

/** A push to the account itself, for example a reminder. Nothing is recorded. */
async function pushToUser(uid, type) {
  return sendToUser(getFirestore().collection("users").doc(uid), type);
}

/**
 * sendToUser for every recipient of an alert. Never throws. Records the
 * outcome on each recipient's emergencyNotifications/{eventId} doc and, with
 * [timeline], also as pushStatus/pushedAt on
 * emergencyEvents/{eventId}/recipients/{uid}.
 */
async function pushToRecipients({recipients, eventId, type, statusField, timeField, timeline = false}) {
  const db = getFirestore();

  await Promise.all(recipients.map(async (uid) => {
    const user = db.collection("users").doc(uid);
    const status = await sendToUser(user, type);
    const pushedAt = FieldValue.serverTimestamp();
    try {
      await user.collection("emergencyNotifications").doc(eventId).update({
        [statusField]: status,
        [timeField]: pushedAt,
      });
    } catch (error) {
      logger.error("Recording push status failed.", {code: String(error?.code || "unknown")});
    }

    // The sender's per-recipient timeline. update(), not set(): events made
    // before the timeline existed have no recipients doc and get none.
    if (timeline) {
      try {
        await db.collection("emergencyEvents").doc(eventId).collection("recipients").doc(uid)
          .update({pushStatus: status, pushedAt, updatedAt: pushedAt});
      } catch (error) {
        logger.error("Recording timeline push status failed.", {code: String(error?.code || "unknown")});
      }
    }
  }));
}

module.exports = {pushToRecipients, pushToUser};
