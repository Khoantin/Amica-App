const {getFirestore, Timestamp, FieldValue} = require("firebase-admin/firestore");
const logger = require("firebase-functions/logger");

// Every email goes through here. The "Trigger Email from Firestore" extension
// sends each doc written to `mail`. Clients can't read or write that
// collection (firestore.rules); only these functions write to it.

const DAY = 24 * 60 * 60 * 1000;
const SUBJECT_MAX = 150;
const TEXT_MAX = 5000;
// Alert emails one sender can trigger per UTC day. "I'm okay now" emails aren't counted.
const DAILY_ALERT_EMAILS = 20;
// Same pattern as firestore.rules uses for trusted contact emails.
const EMAIL = /^[^@ ]+@[^@ ]+[.][^@ .]+$/;

function validEmail(value) {
  return typeof value === "string" && value.length <= 254 &&
    EMAIL.test(value) && !/[\u0000-\u001f\u007f]/.test(value);
}

/** One line, no control characters, so it can't add mail headers. */
function cleanSubject(value) {
  return Array.from(String(value).replace(/[\u0000-\u001f\u007f]+/g, " ").replace(/\s+/g, " ").trim())
    .slice(0, SUBJECT_MAX).join("");
}

/** Plain text only; the extension gets no html field, so nothing is rendered. */
function cleanText(value) {
  return Array.from(String(value).replace(/\r\n?/g, "\n").replace(/[\u0000-\u0009\u000b-\u001f\u007f]/g, ""))
    .slice(0, TEXT_MAX).join("");
}

/** The doc the extension reads. expireAt lets a TTL policy delete it a day later. */
function mailDoc({to, subject, text}, now = Date.now()) {
  if (!validEmail(to)) throw new Error("Invalid email address.");
  return {to, message: {subject: cleanSubject(subject), text: cleanText(text)},
    expireAt: Timestamp.fromMillis(now + DAY)};
}

/** In a transaction: create() makes the same id impossible to send twice. */
function queueMail(transaction, id, mail) {
  transaction.create(getFirestore().collection("mail").doc(id), mailDoc(mail));
}

/** Same as the app's SMS location line (EmergencySmsLogic.buildSmsText) without the local time. */
function locationLine(location) {
  if (!location) return "";
  return `Location: https://maps.google.com/?q=${location.latitude.toFixed(6)},${location.longitude.toFixed(6)} ` +
    `(accuracy ~${Math.trunc(location.accuracyMeters)} m)`;
}

/** Never the app's name: the subject is what shows on a lock screen. */
function alertEmail(senderName, message, location) {
  const line = locationLine(location);
  return {
    subject: senderName ? `Please check on ${senderName}` : "Please check on someone you know",
    text: line ? `${message.trim()}\n${line}` : message.trim(),
  };
}

// Same words as the app's "okay" text (EmergencySmsLogic.OKAY_TEXT).
function okayEmail(senderName) {
  return {
    subject: senderName ? `Update from ${senderName}` : "Update from someone you know",
    text: "Update: I'm okay now. You can ignore my last message.",
  };
}

/** Lower-cased, de-duplicated, at most [max]. */
function distinctAddresses(emails, max = 10) {
  return [...new Set(emails.map((email) => email.trim().toLowerCase()))].slice(0, max);
}

/** Read inside the transaction, before any write. */
async function readEmailQuota(transaction, uid) {
  const ref = getFirestore().collection("emailLimits").doc(uid);
  const day = new Date(Date.now()).toISOString().slice(0, 10);
  const limit = await transaction.get(ref);
  const used = limit.get("day") === day && Number.isInteger(limit.get("count")) ? limit.get("count") : 0;
  return {ref, day, used, left: Math.max(0, DAILY_ALERT_EMAILS - used)};
}

/**
 * Queues one alert email per address and keeps the addresses (server-only) so
 * a cancellation can follow up. Returns how many were queued.
 */
function queueAlertEmails(transaction, {eventId, uid, senderName, addresses, message, location, quota}) {
  const to = addresses.slice(0, quota.left);
  if (to.length === 0) return 0;
  const email = alertEmail(senderName, message, location);
  to.forEach((address, index) => queueMail(transaction, `${eventId}_alert_${index}`, {to: address, ...email}));
  const now = Date.now();
  // expireAt: a TTL policy deletes the count after 2 days and the addresses after 7.
  transaction.set(quota.ref, {day: quota.day, count: quota.used + to.length,
    expireAt: Timestamp.fromMillis(now + 2 * DAY)});
  transaction.create(getFirestore().collection("emailAlerts").doc(eventId), {
    ownerId: uid, to, senderName, createdAt: FieldValue.serverTimestamp(),
    expireAt: Timestamp.fromMillis(now + 7 * DAY),
  });
  return to.length;
}

/** The emailed addresses of [eventId], read inside the cancelling transaction. */
async function readEmailAlert(transaction, eventId) {
  return transaction.get(getFirestore().collection("emailAlerts").doc(eventId));
}

function queueOkayEmails(transaction, eventId, emailAlert) {
  if (!emailAlert.exists) return 0;
  const to = (emailAlert.get("to") ?? []).filter(validEmail);
  const email = okayEmail(emailAlert.get("senderName") ?? "");
  to.forEach((address, index) => queueMail(transaction, `${eventId}_okay_${index}`, {to: address, ...email}));
  return to.length;
}

const NOTICES = {
  connection_request: "A new connection request is waiting in your account. " +
    "If you didn't expect it, you can decline it the next time you sign in.",
  paused: "Your account has been paused. If you think this is a mistake, contact support.",
  reactivated: "Your account is active again.",
};

/**
 * Best effort, after the change has committed: only when the user turned
 * account emails on, and only to their verified sign-in address. [id] makes a
 * repeat of the same notice a no-op.
 */
async function sendAccountNotice(uid, kind, id) {
  try {
    const db = getFirestore();
    const profile = await db.collection("users").doc(uid).get();
    if (profile.get("securityEmailOptIn") !== true) return false;
    const {getAuth} = require("firebase-admin/auth");
    const user = await getAuth().getUser(uid);
    if (!user.emailVerified || !validEmail(user.email)) return false;
    await db.collection("mail").doc(`notice_${id}`)
      .create(mailDoc({to: user.email, subject: "Account notice", text: NOTICES[kind]}));
    return true;
  } catch (error) {
    // An already-sent notice (same id) lands here too.
    logger.warn("Account notice not queued.", {kind, code: String(error?.code || "unknown")});
    return false;
  }
}

module.exports = {validEmail, cleanSubject, cleanText, mailDoc, queueMail, locationLine, alertEmail, okayEmail,
  distinctAddresses, readEmailQuota, queueAlertEmails, readEmailAlert, queueOkayEmails, sendAccountNotice,
  DAILY_ALERT_EMAILS};
