const {onCall, HttpsError} = require("firebase-functions/v2/https");
const {getFirestore, FieldValue} = require("firebase-admin/firestore");
const logger = require("firebase-functions/logger");
const {pushToRecipients} = require("./emergencyPush");

// How the sender started the alert. Absent means the Send screen's button.
const TRIGGERS = new Set(["emergency_button", "cover_gesture", "voice_duress"]);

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

// All-or-nothing refusal that tells the sender's app which contact to fix.
function ineligible(contactId, reason, message) {
  return new HttpsError("failed-precondition", message, {contactId, reason});
}

exports.sendEmergencyInAppAlert = onCall(
  {region: "us-central1", maxInstances: 3, timeoutSeconds: 60, memory: "256MiB"},
  async (request) => {
    if (!request.auth) {
      throw new HttpsError("unauthenticated", "Please sign in to send an alert.");
    }
    const uid = request.auth.uid;
    const input = request.data;
    if (!input || typeof input !== "object" || Array.isArray(input) ||
        Object.keys(input).some((key) => !["requestId", "contactIds", "location", "message", "trigger"].includes(key))) {
      throw new HttpsError("invalid-argument", "Invalid alert request.");
    }
    // Optional one-off message; the saved preset is used when absent.
    let messageOverride = null;
    if (input.message !== undefined && input.message !== null) {
      messageOverride = typeof input.message === "string" ? input.message.trim() : "";
      if (!messageOverride || messageOverride.length > 1000) {
        throw new HttpsError("invalid-argument", "The alert message must be 1 to 1000 characters.");
      }
    }
    const trigger = input.trigger ?? "emergency_button";
    if (!TRIGGERS.has(trigger)) {
      throw new HttpsError("invalid-argument", "Invalid alert trigger.");
    }
    if (typeof input.requestId !== "string" ||
        !/^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i.test(input.requestId)) {
      throw new HttpsError("invalid-argument", "Invalid request ID.");
    }
    if (!Array.isArray(input.contactIds) || input.contactIds.length < 1 ||
        input.contactIds.length > 10 || !input.contactIds.every(validDocumentId)) {
      throw new HttpsError("invalid-argument", "Select between 1 and 10 contacts.");
    }
    const contactIds = [...new Set(input.contactIds)].sort();
    const location = parseLocation(input.location);
    const db = getFirestore();
    const ownerRef = db.collection("users").doc(uid);
    const settingsRef = ownerRef.collection("emergencySettings").doc("preset");
    const eventId = `${uid}_${input.requestId.toLowerCase()}`;
    const eventRef = db.collection("emergencyEvents").doc(eventId);
    const limitRef = db.collection("emergencyRateLimits").doc(uid);

    let outcome;
    try {
      outcome = await db.runTransaction(async (transaction) => {
        const owner = await transaction.get(ownerRef);
        if (!owner.exists || owner.get("accountStatus") !== "active") {
          throw new HttpsError("permission-denied", "An active account is required.");
        }
        const existingEvent = await transaction.get(eventRef);
        if (existingEvent.exists) {
          const previous = existingEvent.data();
          // A retry must repeat the same override (or none); the saved
          // preset may have changed since, so it isn't compared.
          const previousOverride = previous.customMessage === true ? previous.message : null;
          if (previous.ownerId !== uid || previous.triggerType !== trigger ||
              JSON.stringify(previous.selectedContactIds) !== JSON.stringify(contactIds) ||
              JSON.stringify(parseLocation(previous.location)) !== JSON.stringify(location) ||
              previousOverride !== messageOverride) {
            throw new HttpsError("failed-precondition", "This request ID was already used for a different alert.");
          }
          return {recipients: [], result: {eventId, state: previous.status,
            inAppRecordCount: previous.recipientIds.length, duplicate: true}};
        }
        // A snapshot is device-reported, not proof of a verified current position.
        // Retrying may deliver an older snapshot; always retain its original time.
        if (location && location.capturedAtMillis > Date.now() + 60000) {
          throw new HttpsError("invalid-argument", "The snapshot time is in the future. Check the device clock.");
        }
        let message = messageOverride;
        if (message === null) {
          const settings = await transaction.get(settingsRef);
          const saved = settings.get("message");
          if (typeof saved !== "string" || !saved.trim() || saved.length > 1000) {
            throw new HttpsError("failed-precondition", "Save your emergency help message first.");
          }
          message = saved.trim();
        }
        const limit = await transaction.get(limitRef);
        const lastCreatedAt = limit.get("lastCreatedAt");
        if (lastCreatedAt && Date.now() - lastCreatedAt.toMillis() < 30000) {
          throw new HttpsError("resource-exhausted", "An alert was recently created. Wait briefly before starting another.");
        }
        // recipientUid -> first contact that points at it, so a recipient
        // refusal can name a contact the sender recognises.
        const contactFor = new Map();
        for (const contactId of contactIds) {
          const contact = await transaction.get(ownerRef.collection("trustedContacts").doc(contactId));
          const linkedUid = contact.get("linkedUserId");
          if (!contact.exists || contact.get("emergencyContact") !== true) {
            throw ineligible(contactId, "not_emergency_contact", "A selected contact isn't an emergency contact. No alert was created.");
          }
          if (contact.get("emergencyInAppOptIn") !== true) {
            throw ineligible(contactId, "in_app_off", "In-app alerts are off for a selected contact. No alert was created.");
          }
          if (!validDocumentId(linkedUid) || linkedUid === uid) {
            throw ineligible(contactId, "not_linked", "A selected contact isn't linked to an app account. No alert was created.");
          }
          if (!contactFor.has(linkedUid)) contactFor.set(linkedUid, contactId);
        }
        for (const [recipientUid, contactId] of contactFor) {
          const recipientRef = db.collection("users").doc(recipientUid);
          const recipient = await transaction.get(recipientRef);
          const preferences = await transaction.get(recipientRef.collection("emergencySettings").doc("preset"));
          if (!recipient.exists || recipient.get("accountStatus") !== "active") {
            throw ineligible(contactId, "recipient_inactive", "A selected recipient's account isn't active. No alert was created.");
          }
          if (preferences.get("receiveInApp") !== true) {
            throw ineligible(contactId, "recipient_not_receiving", "A selected recipient isn't receiving in-app alerts. No alert was created.");
          }
        }
        const timestamp = FieldValue.serverTimestamp();
        const recipients = [...contactFor.keys()].sort();
        const optionalLocation = location ? {location} : {};
        const senderName = senderNameFrom(owner.get("displayName"));
        transaction.create(eventRef, {
          ownerId: uid, recipientIds: recipients, selectedContactIds: contactIds,
          triggerType: trigger, status: "active", message,
          customMessage: messageOverride !== null,
          startedAt: timestamp, updatedAt: timestamp, ...optionalLocation,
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
        transaction.set(limitRef, {lastCreatedAt: timestamp});
        return {recipients,
          result: {eventId, state: "active", inAppRecordCount: recipients.length, duplicate: false}};
      });
    } catch (error) {
      if (error instanceof HttpsError) throw error;
      logger.error("Emergency in-app alert failed.", {code: String(error.code || "unknown")});
      throw new HttpsError("internal", "Could not confirm the alert. Retry the same request.");
    }

    // Only after the commit, and never for a duplicate retry. Push is best
    // effort: it can't fail or change the result of a confirmed alert.
    if (!outcome.result.duplicate) {
      await pushToRecipients({recipients: outcome.recipients, eventId, type: "emergency_alert",
        statusField: "pushStatus", timeField: "pushedAt", timeline: true}).catch(() => {});
    }
    return outcome.result;
  }
);
