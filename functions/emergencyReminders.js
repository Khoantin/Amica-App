const {onSchedule} = require("firebase-functions/v2/scheduler");
const {getFirestore, FieldValue, Timestamp} = require("firebase-admin/firestore");
const logger = require("firebase-functions/logger");
const {reminderStepMillis} = require("./emergencyEvents");
const {pushToUser} = require("./emergencyPush");

// Escalation: if nobody acts on an alert, its recipients are reminded at 5 and
// 10 minutes. nextReminderAt is on an alert only while a reminder may be due;
// createAlert sets it, so older alerts never have one.

const MAX_AGE = 15 * 60 * 1000;
const SWEEP_LIMIT = 100;
const HELPING = new Set(["calling", "on_my_way"]);

/**
 * The reminder due for one alert, decided and saved in one transaction. The
 * push comes after, so a reminder may be lost but is never sent twice.
 */
async function remind(eventId) {
  const db = getFirestore();
  const eventRef = db.collection("emergencyEvents").doc(eventId);
  const users = db.collection("users");

  const recipients = await db.runTransaction(async (transaction) => {
    const event = await transaction.get(eventRef);
    const now = Date.now();
    const due = event.exists ? event.get("nextReminderAt") : null;
    // Another sweep handled it, or a response stopped it.
    if (!due || due.toMillis() > now) return [];
    const stop = (extra = {}) => {
      transaction.update(eventRef, {nextReminderAt: FieldValue.delete(), ...extra});
      return [];
    };

    const startedAt = event.get("startedAt");
    if (event.get("status") !== "active" || !startedAt || now - startedAt.toMillis() > MAX_AGE) return stop();
    const owner = await transaction.get(users.doc(event.get("ownerId")));
    if (!owner.exists || owner.get("accountStatus") !== "active") return stop();
    const timeline = (await transaction.get(eventRef.collection("recipients"))).docs;
    if (timeline.some((doc) => HELPING.has(doc.get("response")))) return stop();

    // Seen isn't a response; Can't help is.
    const waiting = [];
    for (const doc of timeline) {
      if (doc.get("response")) continue;
      const account = await transaction.get(users.doc(doc.id));
      const noticeRef = users.doc(doc.id).collection("emergencyNotifications").doc(eventId);
      const notice = await transaction.get(noticeRef);
      if (account.exists && account.get("accountStatus") === "active" && notice.exists) {
        waiting.push({uid: doc.id, noticeRef});
      }
    }

    const step = reminderStepMillis(event.get("testReminders") === true);
    const last = now >= startedAt.toMillis() + 2 * step;
    const sentAt = Timestamp.fromMillis(now);
    // A time is recorded only if the reminder had someone to go to.
    const sent = waiting.length > 0 ? {remindersSentAt: [...(event.get("remindersSentAt") ?? []), sentAt]} : {};
    for (const {noticeRef} of waiting) transaction.update(noticeRef, {remindedAt: sentAt});
    if (last) {
      stop({...sent, unansweredAt: sentAt});
    } else {
      transaction.update(eventRef, {...sent, nextReminderAt: Timestamp.fromMillis(startedAt.toMillis() + 2 * step)});
    }
    return waiting.map(({uid}) => uid);
  });

  // The same push as the alert itself, so it looks the same.
  await Promise.all(recipients.map((uid) => pushToUser(uid, "emergency_alert")));
}

// shortcut: 100 alerts a minute, oldest first; page through them if that's ever not enough.
exports.sweepEmergencyReminders = onSchedule(
  {schedule: "* * * * *", region: "us-central1", maxInstances: 1, timeoutSeconds: 60, memory: "256MiB"},
  async () => {
    const due = await getFirestore().collection("emergencyEvents")
      .where("nextReminderAt", "<=", Timestamp.fromMillis(Date.now()))
      .orderBy("nextReminderAt").limit(SWEEP_LIMIT).get();
    // One alert's failure never stops the others; the next sweep tries it again.
    await Promise.all(due.docs.map((doc) => remind(doc.id).catch((error) =>
      logger.error("Emergency reminder failed.", {code: String(error?.code || "unknown")}))));
  }
);
