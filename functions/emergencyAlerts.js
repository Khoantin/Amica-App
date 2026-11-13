const {onCall, HttpsError} = require("firebase-functions/v2/https");
const {getFirestore, FieldValue} = require("firebase-admin/firestore");
const logger = require("firebase-functions/logger");

function validDocumentId(value) {
  return typeof value === "string" &&
    value.length > 0 &&
    Buffer.byteLength(value, "utf8") <= 1500 &&
    !value.includes("/") &&
    value !== "." &&
    value !== "..";
}

exports.sendEmergencyInAppAlert = onCall(
  {
    region: "us-central1",
    maxInstances: 3,
    timeoutSeconds: 60,
    memory: "256MiB",
  },
  async (request) => {
    if (!request.auth) {
      throw new HttpsError(
        "unauthenticated",
        "Please sign in to send an alert."
      );
    }

    const uid = request.auth.uid;
    const input = request.data;

    if (
      !input ||
      typeof input !== "object" ||
      Array.isArray(input) ||
      Object.keys(input).some(
        (key) => !["requestId", "contactIds"].includes(key)
      )
    ) {
      throw new HttpsError("invalid-argument", "Invalid alert request.");
    }

    // The app must reuse this UUID when retrying the same activation.
    if (
      typeof input.requestId !== "string" ||
      !/^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i
        .test(input.requestId)
    ) {
      throw new HttpsError("invalid-argument", "Invalid request ID.");
    }

    if (
      !Array.isArray(input.contactIds) ||
      input.contactIds.length < 1 ||
      input.contactIds.length > 10 ||
      !input.contactIds.every(validDocumentId)
    ) {
      throw new HttpsError(
        "invalid-argument",
        "Select between 1 and 10 contacts."
      );
    }

    const contactIds = [...new Set(input.contactIds)].sort();

    const db = getFirestore();
    const ownerRef = db.collection("users").doc(uid);
    const settingsRef = ownerRef.collection("emergencySettings").doc("preset");

    // Sender-scoped deterministic ID prevents duplicate writes on retries.
    const eventId = `${uid}_${input.requestId.toLowerCase()}`;
    const eventRef = db.collection("emergencyEvents").doc(eventId);
    const limitRef = db.collection("emergencyRateLimits").doc(uid);

    try {
      return await db.runTransaction(async (transaction) => {
        const owner = await transaction.get(ownerRef);

        if (!owner.exists || owner.get("accountStatus") !== "active") {
          throw new HttpsError(
            "permission-denied",
            "An active account is required."
          );
        }

        const existingEvent = await transaction.get(eventRef);

        if (existingEvent.exists) {
          const previous = existingEvent.data();

          if (
            previous.ownerId !== uid ||
            previous.triggerType !== "emergency_button" ||
            JSON.stringify(previous.selectedContactIds) !==
              JSON.stringify(contactIds)
          ) {
            throw new HttpsError(
              "failed-precondition",
              "This request ID was already used for a different alert."
            );
          }

          return {
            eventId,
            state: previous.status,
            inAppRecordCount: previous.recipientIds.length,
            duplicate: true,
          };
        }

        const settings = await transaction.get(settingsRef);
        const message = settings.get("message");

        if (
          typeof message !== "string" ||
          message.trim().length === 0 ||
          message.length > 1000
        ) {
          throw new HttpsError(
            "failed-precondition",
            "Save your emergency help message first."
          );
        }

        const limit = await transaction.get(limitRef);
        const lastCreatedAt = limit.get("lastCreatedAt");
        const now = Date.now();

        // Initial safeguard: at most one NEW alert every 30 seconds.
        // Retries of an existing request return above without resending.
        if (
          lastCreatedAt &&
          now - lastCreatedAt.toMillis() < 30000
        ) {
          throw new HttpsError(
            "resource-exhausted",
            "An alert was recently created. Wait briefly before starting another."
          );
        }

        const recipientIds = new Set();

        // Resolve destinations from the sender's own saved contacts.
        for (const contactId of contactIds) {
          const contact = await transaction.get(
            ownerRef.collection("trustedContacts").doc(contactId)
          );

          const linkedUid = contact.get("linkedUserId");

          if (
            !contact.exists ||
            contact.get("emergencyContact") !== true ||
            contact.get("emergencyInAppOptIn") !== true ||
            !validDocumentId(linkedUid) ||
            linkedUid === uid
          ) {
            throw new HttpsError(
              "failed-precondition",
              "A selected contact is not configured for in-app alerts."
            );
          }

          recipientIds.add(linkedUid);
        }

        // Each recipient must have enabled receiving in-app alerts.
        for (const recipientUid of recipientIds) {
          const recipientRef = db.collection("users").doc(recipientUid);
          const recipient = await transaction.get(recipientRef);
          const preferences = await transaction.get(
            recipientRef.collection("emergencySettings").doc("preset")
          );

          if (
            !recipient.exists ||
            recipient.get("accountStatus") !== "active" ||
            preferences.get("receiveInApp") !== true
          ) {
            throw new HttpsError(
              "failed-precondition",
              "A selected recipient is unavailable for in-app alerts. No alert was created."
            );
          }
        }

        // All reads are complete before the first write.
        const timestamp = FieldValue.serverTimestamp();
        const recipients = [...recipientIds].sort();

        transaction.create(eventRef, {
          ownerId: uid,
          recipientIds: recipients,
          selectedContactIds: contactIds,
          triggerType: "emergency_button",
          status: "active",
          message: message.trim(),
          startedAt: timestamp,
          updatedAt: timestamp,
        });

        for (const recipientUid of recipients) {
          const notificationRef = db.collection("users")
            .doc(recipientUid)
            .collection("emergencyNotifications")
            .doc(eventId);

          transaction.create(notificationRef, {
            eventId,
            senderUid: uid,
            type: "emergency_button",
            message: message.trim(),
            createdAt: timestamp,
            read: false,
          });
        }

        transaction.set(limitRef, {
          lastCreatedAt: timestamp,
        });

        return {
          eventId,
          state: "active",
          inAppRecordCount: recipients.length,
          duplicate: false,
        };
      });
    } catch (error) {
      if (error instanceof HttpsError) {
        throw error;
      }

      // Do not log the message, contacts, or location.
      logger.error("Emergency in-app alert failed.", {
        code: String(error.code || "unknown"),
      });

      throw new HttpsError(
        "internal",
        "Could not confirm the alert. Retry the same request."
      );
    }
  }
);