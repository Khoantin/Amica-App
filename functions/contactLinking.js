const {onCall, HttpsError} = require("firebase-functions/v2/https");
const {getFirestore, FieldValue, Timestamp} = require("firebase-admin/firestore");
const {getAuth} = require("firebase-admin/auth");
const logger = require("firebase-functions/logger");

const options = {
  region: "us-central1",
  maxInstances: 3,
  timeoutSeconds: 30,
  memory: "256MiB",
};

const RATE_LIMIT = 10;
const RATE_WINDOW_MS = 60 * 60 * 1000;
const MAX_CONTACTS_SCANNED = 200;
const VALID_ROLES = new Set(["user", "support", "admin"]);

// Every "didn't link" outcome returns exactly this, whether the email has no
// account, an unverified one, an inactive one, or one that hasn't added the
// caller back, so the call can't be used to check which emails exist.
const NOT_LINKED = Object.freeze({
  linked: false,
  message: "Not linked yet: both people need to add each other's email, then tap Link.",
});

function normalizeEmail(value) {
  return typeof value === "string" ? value.trim().toLowerCase() : "";
}

function requireUid(request) {
  if (!request.auth) throw new HttpsError("unauthenticated", "Please sign in.");
  return request.auth.uid;
}

function checkContactId(data) {
  if (!data || typeof data !== "object" || Array.isArray(data) ||
      Object.keys(data).some((key) => key !== "contactId")) {
    throw new HttpsError("invalid-argument", "Invalid request.");
  }
  const id = data.contactId;
  if (typeof id !== "string" || id.length === 0 || id.length > 128 ||
      id.includes("/") || id === "." || id === "..") {
    throw new HttpsError("invalid-argument", "Invalid contact.");
  }
  return id;
}

function isActive(snapshot) {
  return snapshot.exists && VALID_ROLES.has(snapshot.get("role")) &&
    snapshot.get("accountStatus") === "active";
}

function validUid(value) {
  return typeof value === "string" && value.length > 0 && value.length <= 128 && !value.includes("/");
}

// Fixed one-hour window per caller. Counts every attempt, including ones that
// end in NOT_LINKED, so the generic answer can't be probed quickly.
async function consumeRateLimit(db, uid) {
  const ref = db.collection("contactLinkLimits").doc(uid);
  await db.runTransaction(async (transaction) => {
    const limit = await transaction.get(ref);
    const now = Date.now();
    const windowStart = limit.exists ? limit.get("windowStartedAt") : null;
    const withinWindow = windowStart && now - windowStart.toMillis() < RATE_WINDOW_MS;
    const count = withinWindow ? limit.get("count") : 0;

    if (!Number.isInteger(count) || count < 0 || count >= RATE_LIMIT) {
      throw new HttpsError("resource-exhausted",
        "Too many link attempts. Try again in an hour.");
    }
    transaction.set(ref, {
      windowStartedAt: withinWindow ? windowStart : Timestamp.fromMillis(now),
      count: count + 1,
    });
  });
}

function handleError(error, operation) {
  if (error instanceof HttpsError) throw error;
  logger.error(`Contact ${operation} failed.`, {code: String(error?.code || "unknown")});
  throw new HttpsError("internal", "Something went wrong. Please try again.");
}

// -----------------------------------------------------------------
// linkTrustedContact
// -----------------------------------------------------------------

exports.linkTrustedContact = onCall(options, async (request) => {
  try {
    const uid = requireUid(request);
    const contactId = checkContactId(request.data);
    const callerEmail = normalizeEmail(request.auth.token?.email);

    // The caller learns only about their own account here.
    if (!callerEmail || request.auth.token?.email_verified !== true) {
      throw new HttpsError("failed-precondition",
        "Verify your own email address before linking contacts.");
    }

    const db = getFirestore();
    await consumeRateLimit(db, uid);

    const users = db.collection("users");
    const callerRef = users.doc(uid);
    const contactRef = callerRef.collection("trustedContacts").doc(contactId);

    const [caller, contact] = await Promise.all([callerRef.get(), contactRef.get()]);
    if (!isActive(caller)) {
      throw new HttpsError("permission-denied", "Your account can't link contacts.");
    }
    if (!contact.exists) {
      throw new HttpsError("not-found", "This contact no longer exists. Reload your contacts.");
    }

    const contactEmail = normalizeEmail(contact.get("email"));
    if (!contactEmail) {
      throw new HttpsError("failed-precondition", "Add this contact's email address first.");
    }
    if (contactEmail === callerEmail) {
      throw new HttpsError("failed-precondition", "This is your own email address.");
    }

    let target;
    try {
      target = await getAuth().getUserByEmail(contactEmail);
    } catch (error) {
      if (error?.code === "auth/user-not-found") return NOT_LINKED;
      throw error;
    }
    // Unverified: someone may have registered an address they don't own.
    if (target.uid === uid || !target.emailVerified || !validUid(target.uid)) return NOT_LINKED;

    const targetRef = users.doc(target.uid);
    const targetContacts = targetRef.collection("trustedContacts");

    return await db.runTransaction(async (transaction) => {
      const [freshCaller, freshContact, targetProfile, theirContacts] = await Promise.all([
        transaction.get(callerRef),
        transaction.get(contactRef),
        transaction.get(targetRef),
        transaction.get(targetContacts.limit(MAX_CONTACTS_SCANNED)),
      ]);

      // Re-checked inside the transaction so a concurrent edit can't slip through.
      if (!isActive(freshCaller) || !freshContact.exists ||
          normalizeEmail(freshContact.get("email")) !== contactEmail) {
        return NOT_LINKED;
      }
      if (!isActive(targetProfile)) return NOT_LINKED;

      // Mutual consent: they must have added the caller's email too.
      const reverse = theirContacts.docs
        .find((doc) => normalizeEmail(doc.get("email")) === callerEmail);
      if (!reverse) return NOT_LINKED;

      transaction.update(contactRef, {linkedUserId: target.uid});
      transaction.update(reverse.ref, {linkedUserId: uid});
      return {linked: true};
    });
  } catch (error) {
    handleError(error, "link");
  }
});

// -----------------------------------------------------------------
// unlinkTrustedContact
// -----------------------------------------------------------------

// Clears the link on the caller's contact and on every contact of the other
// person that points back at the caller. In-app delivery is switched off on
// both, since an alert to an unlinked contact would fail.
exports.unlinkTrustedContact = onCall(options, async (request) => {
  try {
    const uid = requireUid(request);
    const contactId = checkContactId(request.data);

    const db = getFirestore();
    const contactRef = db.collection("users").doc(uid)
      .collection("trustedContacts").doc(contactId);

    return await db.runTransaction(async (transaction) => {
      const contact = await transaction.get(contactRef);
      if (!contact.exists) {
        throw new HttpsError("not-found", "This contact no longer exists. Reload your contacts.");
      }

      const otherUid = contact.get("linkedUserId");
      const reverse = validUid(otherUid) && otherUid !== uid ?
        (await transaction.get(db.collection("users").doc(otherUid)
          .collection("trustedContacts").where("linkedUserId", "==", uid))).docs :
        [];

      const cleared = {linkedUserId: FieldValue.delete(), emergencyInAppOptIn: false};
      if (otherUid !== undefined && otherUid !== null) {
        transaction.update(contactRef, cleared);
      }
      reverse.forEach((doc) => transaction.update(doc.ref, cleared));

      return {unlinked: true};
    });
  } catch (error) {
    handleError(error, "unlink");
  }
});
