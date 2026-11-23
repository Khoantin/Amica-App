
const {onCall, HttpsError} = require("firebase-functions/v2/https");
const {getFirestore, Timestamp} = require("firebase-admin/firestore");
const logger = require("firebase-functions/logger");

const DAY_MILLIS = 24 * 60 * 60 * 1000;

exports.getAdminEmergencyStats = onCall(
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
        "Please sign in to continue."
      );
    }

    const db = getFirestore();

    try {
      const profile = await db
        .collection("users")
        .doc(request.auth.uid)
        .get();

      if (
        !profile.exists ||
        profile.get("role") !== "admin" ||
        profile.get("accountStatus") !== "active"
      ) {
        throw new HttpsError(
          "permission-denied",
          "An active administrator account is required."
        );
      }

      const now = Date.now();
      const events = db.collection("emergencyEvents");

      const count = async (query) =>
        (await query.count().get()).data().count;

      const last30 = events.where(
        "startedAt",
        ">=",
        Timestamp.fromMillis(now - 30 * DAY_MILLIS)
      );

      const [
        activeNow,
        startedLast7Days,
        startedLast30Days,
        cancelledLast30Days,
        emergencyButton,
        voiceDuress,
      ] = await Promise.all([
        count(events.where("status", "==", "active")),
        count(
          events.where(
            "startedAt",
            ">=",
            Timestamp.fromMillis(now - 7 * DAY_MILLIS)
          )
        ),
        count(last30),
        count(last30.where("status", "==", "cancelled")),
        count(
          last30.where(
            "triggerType",
            "==",
            "emergency_button"
          )
        ),
        count(
          last30.where(
            "triggerType",
            "==",
            "voice_duress"
          )
        ),
      ]);

      // Seven complete UTC calendar-day buckets,
      // including today.
      const todayStart = Math.floor(now / DAY_MILLIS) * DAY_MILLIS;

      const dailyActivity = await Promise.all(
        Array.from({length: 7}, async (_, index) => {
          const startMillis =
            todayStart - (6 - index) * DAY_MILLIS;

          const endMillis = startMillis + DAY_MILLIS;

          const dailyQuery = events
            .where(
              "startedAt",
              ">=",
              Timestamp.fromMillis(startMillis)
            )
            .where(
              "startedAt",
              "<",
              Timestamp.fromMillis(endMillis)
            );

          const date = new Date(startMillis)
            .toISOString()
            .slice(0, 10);

          return {
            date,
            count: await count(dailyQuery),
          };
        })
      );

      return {
        activeNow,
        startedLast7Days,
        startedLast30Days,
        cancelledLast30Days,
        byTrigger: {
          emergency_button: emergencyButton,
          voice_duress: voiceDuress,
        },
        dailyActivity,
        generatedAtMillis: now,
      };
    } catch (error) {
      if (error instanceof HttpsError) {
        throw error;
      }

      logger.error(
        "Admin emergency statistics failed.",
        error
      );

      throw new HttpsError(
        "internal",
        "Unable to load emergency activity. Please try again."
      );
    }
  }
);
