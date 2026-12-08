const {onCall, HttpsError} = require("firebase-functions/v2/https");
const {onSchedule} = require("firebase-functions/v2/scheduler");
const {getFirestore, FieldValue, Timestamp} = require("firebase-admin/firestore");
const logger = require("firebase-functions/logger");
const {validDocumentId, parseLocation, createAlert, DURESS_LEAD, withLead, senderNameFrom} = require("./emergencyEvents");
const {validEmail, distinctAddresses, readEmailQuota, queueAlertEmails} = require("./mail");
const {pushToRecipients, pushToUser} = require("./emergencyPush");
const {sweepLocationShares} = require("./locationShares");

// Check-on-me timer: one per account, in checkInTimers/{uid}. Written only
// here; the owner can read it. nextActionAt is when the sweep looks at it next.

const MINUTE = 60 * 1000;
const REMIND_BEFORE = 5 * MINUTE;
const GRACE = 2 * MINUTE;
const KEEP_ENDED = 24 * 60 * MINUTE;
const MIN_MINUTES = 10;
const MAX_MINUTES = 12 * 60;
// Only debug builds of the app offer it.
const TEST_MINUTES = 2;
const EXTENSIONS = new Set([15, 30, 60]);
const NOTE_MAX = 200;
const MAX_RECIPIENTS = 10;
const DEFAULT_MESSAGE = "Please check on me. I need help.";
// After a long outage, don't alert anyone about yesterday.
const MAX_LATE = 12 * 60 * MINUTE;
// Longer than one sweep can run, so only an interrupted one is picked up again.
const PUSH_RETRY = 2 * MINUTE;
const SWEEP_LIMIT = 100;

const options = {region: "us-central1", maxInstances: 3, timeoutSeconds: 60, memory: "256MiB"};
const UUID_V4 = /^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i;

// reason tells the app what to say.
function refused(reason, message) {
  return new HttpsError("failed-precondition", message, {reason});
}

function parseInput(request, keys) {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Please sign in to use the check-in timer.");
  }
  const input = request.data;
  if (!input || typeof input !== "object" || Array.isArray(input) ||
      Object.keys(input).some((key) => !keys.includes(key)) ||
      typeof input.timerId !== "string" || !UUID_V4.test(input.timerId)) {
    throw new HttpsError("invalid-argument", "Invalid timer request.");
  }
  return {uid: request.auth.uid, timerId: input.timerId.toLowerCase(), input};
}

function parseNote(value) {
  if (value === undefined || value === null) return "";
  if (typeof value !== "string" || value.trim().length > NOTE_MAX) {
    throw new HttpsError("invalid-argument", "The note can be up to 200 characters.");
  }
  return value.trim();
}

function refsFor(uid) {
  const db = getFirestore();
  return {owner: db.collection("users").doc(uid), timer: db.collection("checkInTimers").doc(uid)};
}

async function requireActiveOwner(transaction, ownerRef) {
  const owner = await transaction.get(ownerRef);
  if (!owner.exists || owner.get("accountStatus") !== "active") {
    throw new HttpsError("permission-denied", "An active account is required.");
  }
  return owner;
}

/** When the sweep next has something to do: the next reminder still to come, then firing. */
function nextActionMillis(endsAt, now) {
  if (endsAt - REMIND_BEFORE > now) return endsAt - REMIND_BEFORE;
  return endsAt > now ? endsAt : endsAt + GRACE;
}

/** What stays for a day after a timer ends: no note and no location. */
function ended(timer, state, now, extra = {}) {
  return {
    timerId: timer.timerId, state, startedAt: timer.startedAt, endsAt: timer.endsAt,
    nextActionAt: Timestamp.fromMillis(now + KEEP_ENDED),
    updatedAt: FieldValue.serverTimestamp(), ...extra,
  };
}

function view(timer, now) {
  const endsAtMillis = timer.endsAt.toMillis();
  return {timerId: timer.timerId, state: timer.state, endsAtMillis,
    fireAtMillis: endsAtMillis + GRACE, serverNowMillis: now, eventId: timer.eventId ?? null};
}

/**
 * The owner's emergency contacts as they are now, leaving out any the server
 * can't alert. One contact per recipient, the first ten by name.
 */
async function reachableContacts(transaction, uid) {
  const users = getFirestore().collection("users");
  const contacts = await transaction.get(users.doc(uid).collection("trustedContacts")
    .where("emergencyContact", "==", true));
  const name = (contact) => String(contact.get("name") ?? "").toLowerCase();
  const sorted = [...contacts.docs].sort((a, b) =>
    name(a) < name(b) ? -1 : name(a) > name(b) ? 1 : a.id < b.id ? -1 : 1);
  const contactFor = new Map();
  for (const contact of sorted) {
    if (contactFor.size >= MAX_RECIPIENTS) break;
    const linkedUid = contact.get("linkedUserId");
    if (contact.get("emergencyInAppOptIn") !== true || !validDocumentId(linkedUid) ||
        linkedUid === uid || contactFor.has(linkedUid)) continue;
    const recipientRef = users.doc(linkedUid);
    const recipient = await transaction.get(recipientRef);
    const preferences = await transaction.get(recipientRef.collection("emergencySettings").doc("preset"));
    if (!recipient.exists || recipient.get("accountStatus") !== "active" ||
        preferences.get("receiveInApp") !== true) continue;
    contactFor.set(linkedUid, contact.id);
  }
  return contactFor;
}

/** Emergency contacts with email on and an address, the first ten by name: [contactId, email]. */
async function emailContacts(transaction, uid) {
  const contacts = await transaction.get(getFirestore().collection("users").doc(uid).collection("trustedContacts")
    .where("emergencyContact", "==", true));
  const name = (contact) => String(contact.get("name") ?? "").toLowerCase();
  return [...contacts.docs]
    .filter((contact) => contact.get("emergencyEmailOptIn") === true && validEmail(contact.get("email")))
    .sort((a, b) => name(a) < name(b) ? -1 : name(a) > name(b) ? 1 : a.id < b.id ? -1 : 1)
    .slice(0, MAX_RECIPIENTS)
    .map((contact) => [contact.id, contact.get("email")]);
}

async function run(what, action) {
  try {
    return await action();
  } catch (error) {
    if (error instanceof HttpsError) throw error;
    logger.error(`Check-in timer ${what} failed.`, {code: String(error?.code || "unknown")});
    throw new HttpsError("internal", "Could not confirm the timer. Please try again.");
  }
}

// Safe to retry: the same timerId returns the timer it started.
exports.startCheckInTimer = onCall(options, async (request) => {
  const {uid, timerId, input} = parseInput(request, ["timerId", "durationMinutes", "note", "location"]);
  const minutes = input.durationMinutes;
  if (!Number.isInteger(minutes) ||
      (minutes !== TEST_MINUTES && (minutes < MIN_MINUTES || minutes > MAX_MINUTES))) {
    throw new HttpsError("invalid-argument", "Choose between 10 minutes and 12 hours.");
  }
  const note = parseNote(input.note);
  const location = parseLocation(input.location);
  const refs = refsFor(uid);

  return run("start", () => getFirestore().runTransaction(async (transaction) => {
    await requireActiveOwner(transaction, refs.owner);
    const now = Date.now();
    const current = await transaction.get(refs.timer);
    if (current.exists) {
      const timer = current.data();
      if (timer.timerId === timerId) return {...view(timer, now), duplicate: true};
      if (timer.state === "active") throw refused("already_active", "A check-in timer is already running.");
      if (timer.pushPending === true) throw refused("busy", "Your last alert is still going out. Try again in a minute.");
    }
    // The timer's alert will use this id, so it can't belong to another one.
    const event = await transaction.get(getFirestore().collection("emergencyEvents").doc(`${uid}_${timerId}`));
    if (event.exists) throw new HttpsError("invalid-argument", "Invalid timer request.");
    if (location && location.capturedAtMillis > now + MINUTE) {
      throw new HttpsError("invalid-argument", "The snapshot time is in the future. Check the device clock.");
    }
    // The server can't text, so it needs at least one contact it can alert in the app or by email.
    // Email needs a verified address; it's checked now because the sweep has no token.
    const emailOk = request.auth.token?.email_verified === true;
    const contacts = await reachableContacts(transaction, uid);
    const emails = emailOk ? await emailContacts(transaction, uid) : [];
    if (contacts.size === 0 && emails.length === 0) {
      throw refused("no_in_app_contact", "At least one emergency contact must be able to get in-app alerts or emails.");
    }
    const endsAt = now + minutes * MINUTE;
    const timer = {
      timerId, state: "active", startedAt: Timestamp.fromMillis(now), endsAt: Timestamp.fromMillis(endsAt),
      nextActionAt: Timestamp.fromMillis(nextActionMillis(endsAt, now)), updatedAt: FieldValue.serverTimestamp(),
      ...(note ? {note} : {}), ...(location ? {location} : {}), ...(emailOk ? {emailOk: true} : {}),
    };
    transaction.set(refs.timer, timer);
    return {...view(timer, now), reachableContacts: contacts.size + emails.length, duplicate: false};
  }));
});

// Accepted until the alert has really gone out, even past the grace period.
// duress: the user checked in during a duress unlock. An active timer fires at
// once instead of ending; a fired one is left alone, and so is a real check-in.
exports.confirmCheckIn = onCall(options, async (request) => {
  const {uid, timerId, input} = parseInput(request, ["timerId", "duress"]);
  if (input.duress !== undefined && input.duress !== true) {
    throw new HttpsError("invalid-argument", "Invalid timer request.");
  }
  const duress = input.duress === true;
  const refs = refsFor(uid);

  const outcome = await run("check-in", () => getFirestore().runTransaction(async (transaction) => {
    await requireActiveOwner(transaction, refs.owner);
    const now = Date.now();
    const current = await transaction.get(refs.timer);
    if (!current.exists || current.get("timerId") !== timerId) {
      throw new HttpsError("not-found", "This timer isn't running.");
    }
    const timer = current.data();
    if (timer.state !== "active") return {reply: view(timer, now)};
    if (duress) {
      const fired = await fire(transaction, refs, uid, timer, now, {duress: true});
      return {alert: fired.recipients ? fired : null,
        reply: view({...timer, state: fired.state, eventId: fired.eventId}, now)};
    }
    transaction.set(refs.timer, ended(timer, "checked_in", now));
    return {reply: view({...timer, state: "checked_in"}, now)};
  }));
  // After the commit, as the sweep does. If it's cut short, the sweep finishes the pushes.
  if (outcome.alert) {
    await pushAlert(refs, timerId, outcome.alert.eventId, outcome.alert.recipients).catch((error) =>
      logger.error("Check-in timer push failed.", {code: String(error?.code || "unknown")}));
  }
  return outcome.reply;
});

exports.extendCheckInTimer = onCall(options, async (request) => {
  const {uid, timerId, input} = parseInput(request, ["timerId", "expectedEndsAtMillis", "addMinutes"]);
  const {expectedEndsAtMillis: expected, addMinutes} = input;
  if (!Number.isSafeInteger(expected) || !EXTENSIONS.has(addMinutes)) {
    throw new HttpsError("invalid-argument", "Invalid timer request.");
  }
  const refs = refsFor(uid);

  return run("extension", () => getFirestore().runTransaction(async (transaction) => {
    await requireActiveOwner(transaction, refs.owner);
    const now = Date.now();
    const current = await transaction.get(refs.timer);
    if (!current.exists || current.get("timerId") !== timerId) {
      throw new HttpsError("not-found", "This timer isn't running.");
    }
    const timer = current.data();
    if (timer.state !== "active") return {...view(timer, now), duplicate: false};
    // A retry of the last extension mustn't add the time twice.
    if (timer.extendedFromMillis === expected && timer.extendedByMinutes === addMinutes) {
      return {...view(timer, now), duplicate: true};
    }
    const endsAt = timer.endsAt.toMillis();
    if (endsAt !== expected) throw refused("changed", "The timer was changed. Check its new time.");
    // From now if it has already ended, so the added time is always real time.
    const newEndsAt = Math.max(endsAt, now) + addMinutes * MINUTE;
    if (newEndsAt - now > MAX_MINUTES * MINUTE) {
      throw refused("too_long", "A timer can have at most 12 hours left.");
    }
    const extended = {
      ...timer, endsAt: Timestamp.fromMillis(newEndsAt),
      nextActionAt: Timestamp.fromMillis(nextActionMillis(newEndsAt, now)),
      extendedFromMillis: expected, extendedByMinutes: addMinutes, updatedAt: FieldValue.serverTimestamp(),
    };
    transaction.set(refs.timer, extended);
    return {...view(extended, now), duplicate: false};
  }));
});

// -----------------------------------------------------------------
// The sweep
// -----------------------------------------------------------------

/** The app builds the same text for SMS (CheckInTimerLogic.alertMessage). */
function alertMessage(note, preset, duress = false) {
  const opening = duress ?
    `I checked in on my timer using my duress code. ${DURESS_LEAD}` :
    "I set a check-in timer and didn't check in as planned.";
  const saved = typeof preset === "string" && preset.trim() ? preset.trim() : DEFAULT_MESSAGE;
  return withLead(opening + (note ? ` Note: ${note}` : ""), saved);
}

/**
 * Creates the alert and ends the timer, in the transaction that checked it's still due.
 * {state, eventId}, plus the recipients to push when it created an alert.
 */
async function fire(transaction, refs, uid, timer, now, {duress = false} = {}) {
  const end = (state, extra = {}) => {
    transaction.set(refs.timer, ended(timer, state, now, {...extra, ...(duress ? {duress: true} : {})}));
    return {state, eventId: extra.eventId ?? null};
  };
  // A duress check-in is never late: it's happening now.
  if (!duress && now - (timer.endsAt.toMillis() + GRACE) > MAX_LATE) return end("missed");
  const owner = await transaction.get(refs.owner);
  if (!owner.exists || owner.get("accountStatus") !== "active") return end("owner_inactive");
  const eventId = `${uid}_${timer.timerId}`;
  const existing = await transaction.get(getFirestore().collection("emergencyEvents").doc(eventId));
  if (existing.exists) return end("fired", {eventId});
  const preset = await transaction.get(refs.owner.collection("emergencySettings").doc("preset"));
  const contacts = await reachableContacts(transaction, uid);
  const emails = timer.emailOk === true ? await emailContacts(transaction, uid) : [];
  const to = distinctAddresses(emails.map(([, email]) => email));
  const quota = to.length > 0 ? await readEmailQuota(transaction, uid) : null;
  if (contacts.size === 0 && (quota?.left ?? 0) === 0) return end("fired_no_recipients");

  // Not limited by emergencyRateLimits: another alert a moment ago mustn't stop this one.
  const message = alertMessage(timer.note, preset.get("message"), duress);
  const recipients = createAlert(transaction, {eventId, uid, owner, recipientUids: contacts.keys(),
    contactIds: [...contacts.values()].sort(), trigger: "check_in_timer",
    message, customMessage: true, location: timer.location ?? null,
    emailContactIds: emails.map(([contactId]) => contactId).sort()});
  if (quota) {
    queueAlertEmails(transaction, {eventId, uid, senderName: senderNameFrom(owner.get("displayName")),
      addresses: to, message, location: timer.location ?? null, quota});
  }
  return {...end("fired", {eventId, pushPending: true, nextActionAt: Timestamp.fromMillis(now + PUSH_RETRY)}), recipients};
}

async function pushAlert(refs, timerId, eventId, recipients) {
  await pushToRecipients({recipients, eventId, type: "emergency_alert",
    statusField: "pushStatus", timeField: "pushedAt", timeline: true});
  await getFirestore().runTransaction(async (transaction) => {
    const current = await transaction.get(refs.timer);
    if (current.get("timerId") !== timerId || current.get("pushPending") !== true) return;
    const {pushPending: _done, ...timer} = current.data();
    transaction.set(refs.timer, {...timer, nextActionAt: Timestamp.fromMillis(Date.now() + KEEP_ENDED)});
  });
}

/** An earlier sweep made the alert but stopped before every push was recorded. */
async function finishPush(refs, timer) {
  const event = await getFirestore().collection("emergencyEvents").doc(timer.eventId).get();
  let recipients = [];
  if (event.get("status") === "active") {
    const timeline = await event.ref.collection("recipients").get();
    recipients = timeline.docs.filter((doc) => !doc.get("pushStatus")).map((doc) => doc.id);
  }
  await pushAlert(refs, timer.timerId, timer.eventId, recipients);
}

/** Whatever is due for one timer. Read again in a transaction: it may have changed since the query. */
async function handleTimer(uid) {
  const refs = refsFor(uid);
  const outcome = await getFirestore().runTransaction(async (transaction) => {
    const current = await transaction.get(refs.timer);
    const now = Date.now();
    if (!current.exists || current.get("nextActionAt").toMillis() > now) return null;
    const timer = current.data();
    if (timer.state !== "active") {
      if (timer.pushPending === true) return {unfinished: timer};
      transaction.delete(refs.timer);
      return null;
    }
    const endsAt = timer.endsAt.toMillis();
    if (now >= endsAt + GRACE) {
      const fired = await fire(transaction, refs, uid, timer, now);
      return fired.recipients ? {alert: fired, timerId: timer.timerId} : null;
    }
    transaction.update(refs.timer, {nextActionAt: Timestamp.fromMillis(now >= endsAt ? endsAt + GRACE : endsAt)});
    return {reminder: true};
  });

  if (outcome?.alert) await pushAlert(refs, outcome.timerId, outcome.alert.eventId, outcome.alert.recipients);
  if (outcome?.unfinished) await finishPush(refs, outcome.unfinished);
  if (outcome?.reminder) await pushToUser(uid, "check_in_reminder");
}

// shortcut: 100 timers a minute, oldest first; page through them if that's ever not enough.
// Also ends live location shares (locationShares.js), so they need no job of their own.
exports.sweepCheckInTimers = onSchedule(
  {schedule: "* * * * *", region: "us-central1", maxInstances: 1, timeoutSeconds: 60, memory: "256MiB"},
  async () => {
    const shares = sweepLocationShares().catch((error) =>
      logger.error("Location share sweep failed.", {code: String(error?.code || "unknown")}));
    try {
      const due = await getFirestore().collection("checkInTimers")
        .where("nextActionAt", "<=", Timestamp.fromMillis(Date.now()))
        .orderBy("nextActionAt").limit(SWEEP_LIMIT).get();
      // One timer's failure never stops the others; the next sweep tries it again.
      await Promise.all(due.docs.map((doc) => handleTimer(doc.id).catch((error) =>
        logger.error("Check-in timer sweep failed.", {code: String(error?.code || "unknown")}))));
    } finally {
      await shares;
    }
  }
);
