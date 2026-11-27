const {test, before, beforeEach, after} = require("node:test");
const fs = require("node:fs");
const path = require("node:path");

const {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails,
} = require("@firebase/rules-unit-testing");

const {
  doc,
  collection,
  query,
  where,
  orderBy,
  getDocs,
  getDoc,
  setDoc,
  updateDoc,
  deleteDoc,
  deleteField,
  serverTimestamp,
  Timestamp,
} = require("firebase/firestore");

let env;

const eventPath = "emergencyEvents/button-test";
const voicePath = "emergencyEvents/voice-test";
const noticePath =
  "users/recipient/emergencyNotifications/button-test";

function database(uid) {
  return uid
    ? env.authenticatedContext(uid).firestore()
    : env.unauthenticatedContext().firestore();
}

function reference(uid, documentPath) {
  return doc(database(uid), documentPath);
}

function cancel(uid, documentPath) {
  return updateDoc(reference(uid, documentPath), {
    status: "cancelled",
    updatedAt: serverTimestamp(),
  });
}

before(async () => {
  if (process.env.FIRESTORE_EMULATOR_HOST !== "127.0.0.1:8085") {
    throw new Error("Run through the configured Firestore emulator.");
  }

  env = await initializeTestEnvironment({
    projectId: "demo-deals-rules",
    firestore: {
      host: "127.0.0.1",
      port: 8085,
      rules: fs.readFileSync(
        path.resolve(__dirname, "../../firestore.rules"),
        "utf8"
      ),
    },
  });
});

beforeEach(async () => {
  await env.clearFirestore();

  await env.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    const timestamp = Timestamp.fromMillis(1000);

    const event = {
      ownerId: "sender",
      recipientIds: ["recipient"],
      triggerType: "emergency_button",
      status: "active",
      message: "TEST ONLY",
      startedAt: timestamp,
      updatedAt: timestamp,
    };

    await setDoc(doc(db, eventPath), event);

    await setDoc(doc(db, voicePath), {
      ownerId: "sender",
      recipientIds: ["recipient"],
      triggerType: "voice_duress",
      status: "active",
      startedAt: timestamp,
      updatedAt: timestamp,
    });

    await setDoc(doc(db, noticePath), {
      eventId: "button-test",
      senderUid: "sender",
      type: "emergency_button",
      message: "TEST ONLY",
      createdAt: timestamp,
      read: false,
    });
  });
});

after(async () => {
  if (env) await env.cleanup();
});

test("sender can read their event", async () => {
  await assertSucceeds(getDoc(reference("sender", eventPath)));
});

test("recipient can read their event", async () => {
  await assertSucceeds(getDoc(reference("recipient", eventPath)));
});

test("unrelated user cannot read the event", async () => {
  await assertFails(getDoc(reference("stranger", eventPath)));
});

test("signed-out user cannot read the event", async () => {
  await assertFails(getDoc(reference(null, eventPath)));
});

test("sender cannot directly cancel a button alert", async () => {
  await assertFails(cancel("sender", eventPath));
});

test("recipient cannot cancel the event", async () => {
  await assertFails(cancel("recipient", eventPath));
});

test("sender can still cancel a voice-duress event", async () => {
  await assertSucceeds(cancel("sender", voicePath));
});

test("recipient cannot cancel a voice-duress event", async () => {
  await assertFails(cancel("recipient", voicePath));
});

test("sender cannot change event recipients", async () => {
  await assertFails(updateDoc(reference("sender", eventPath), {
    recipientIds: ["stranger"],
  }));
});

test("sender cannot delete an event", async () => {
  await assertFails(deleteDoc(reference("sender", eventPath)));
});

test("client cannot create a button alert", async () => {
  await assertFails(setDoc(
    reference("sender", "emergencyEvents/forged"),
    {
      ownerId: "sender",
      recipientIds: ["recipient"],
      triggerType: "emergency_button",
      status: "active",
      startedAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    }
  ));
});

test("client cannot create a duress passcode alert", async () => {
  await assertFails(setDoc(
    reference("sender", "emergencyEvents/forged-duress"),
    {
      ownerId: "sender",
      recipientIds: ["recipient"],
      triggerType: "duress_passcode",
      status: "active",
      startedAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    }
  ));
});

test("sender cannot directly cancel a duress passcode alert, unlike a voice-duress one", async () => {
  const duressPath = "emergencyEvents/duress-test";
  await env.withSecurityRulesDisabled(async (context) => {
    await setDoc(doc(context.firestore(), duressPath), {
      ownerId: "sender",
      recipientIds: ["recipient"],
      triggerType: "duress_passcode",
      status: "active",
      startedAt: Timestamp.fromMillis(1000),
      updatedAt: Timestamp.fromMillis(1000),
    });
  });
  await assertFails(cancel("sender", duressPath));
  await assertSucceeds(cancel("sender", voicePath));
});

test("recipient can read their notification", async () => {
  await assertSucceeds(getDoc(reference("recipient", noticePath)));
});

test("sender cannot read the recipient's private inbox", async () => {
  await assertFails(getDoc(reference("sender", noticePath)));
});

test("unrelated user cannot read the notification", async () => {
  await assertFails(getDoc(reference("stranger", noticePath)));
});

test("signed-out user cannot read the notification", async () => {
  await assertFails(getDoc(reference(null, noticePath)));
});

test("recipient can mark a notification read", async () => {
  await assertSucceeds(updateDoc(reference("recipient", noticePath), {
    read: true,
  }));
});

test("recipient cannot rewrite the notification message", async () => {
  await assertFails(updateDoc(reference("recipient", noticePath), {
    message: "Changed",
    read: true,
  }));
});

test("recipient cannot mark a notification cancelled", async () => {
  await assertFails(updateDoc(reference("recipient", noticePath), {
    status: "cancelled",
  }));
});

test("recipient cannot create a notification", async () => {
  await assertFails(setDoc(
    reference("recipient", "users/recipient/emergencyNotifications/forged"),
    {message: "Forged", read: false}
  ));
});

test("recipient cannot delete a notification", async () => {
  await assertFails(deleteDoc(reference("recipient", noticePath)));
});

// SUPPORT LINK APPROVAL TESTS

const supportLinkPath = "supportLinks/pair-user_pair-support";

async function seedSupportLink({
  userStatus = "active",
  supportStatus = "active",
  linkStatus = "pending",
} = {}) {
  await env.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();

    await setDoc(doc(db, "users/pair-user"), {
      role: "user",
      accountStatus: userStatus,
    });

    await setDoc(doc(db, "users/pair-support"), {
      role: "support",
      accountStatus: supportStatus,
    });

    await setDoc(doc(db, supportLinkPath), {
      userId: "pair-user",
      supportId: "pair-support",
      status: linkStatus,
      createdAt: Timestamp.fromMillis(1000),
    });
  });
}

for (const status of ["accepted", "rejected"]) {
  test(`User can set a pending support request to ${status}`, async () => {
    await seedSupportLink();

    await assertSucceeds(
      updateDoc(reference("pair-user", supportLinkPath), {status})
    );
  });

  test(`Support cannot set its own request to ${status}`, async () => {
    await seedSupportLink();

    await assertFails(
      updateDoc(reference("pair-support", supportLinkPath), {status})
    );
  });
}

test("unrelated account cannot approve a support request", async () => {
  await seedSupportLink();

  await assertFails(
    updateDoc(reference("stranger", supportLinkPath), {
      status: "accepted",
    })
  );
});

test("signed-out account cannot approve a support request", async () => {
  await seedSupportLink();

  await assertFails(
    updateDoc(reference(null, supportLinkPath), {
      status: "accepted",
    })
  );
});

test("inactive User cannot approve a support request", async () => {
  await seedSupportLink({userStatus: "inactive"});

  await assertFails(
    updateDoc(reference("pair-user", supportLinkPath), {
      status: "accepted",
    })
  );
});

test("User cannot approve a request from inactive Support", async () => {
  await seedSupportLink({supportStatus: "inactive"});

  await assertFails(
    updateDoc(reference("pair-user", supportLinkPath), {
      status: "accepted",
    })
  );
});

test("User cannot change an already accepted request", async () => {
  await seedSupportLink({linkStatus: "accepted"});

  await assertFails(
    updateDoc(reference("pair-user", supportLinkPath), {
      status: "rejected",
    })
  );
});

test("User cannot change the Support ID while approving", async () => {
  await seedSupportLink();

  // Make the replacement a valid active Support account so that
  // this test checks participant immutability, not a missing profile.
  await env.withSecurityRulesDisabled(async (context) => {
    await setDoc(doc(context.firestore(), "users/other-support"), {
      role: "support",
      accountStatus: "active",
    });
  });

  await assertFails(
    updateDoc(reference("pair-user", supportLinkPath), {
      status: "accepted",
      supportId: "other-support",
    })
  );
});

// CLIENTS MUST NOT BYPASS PAIRING

for (const uid of ["pair-user", "pair-support"]) {
  test(`${uid} cannot directly create a support request`, async () => {
    await seedSupportLink();

    await env.withSecurityRulesDisabled(async (context) => {
      await deleteDoc(doc(context.firestore(), supportLinkPath));
    });

    await assertFails(
      setDoc(reference(uid, supportLinkPath), {
        userId: "pair-user",
        supportId: "pair-support",
        status: "pending",
        createdAt: serverTimestamp(),
      })
    );
  });
}

// PAIRING COLLECTIONS ARE BACKEND-ONLY

const privatePairingPaths = [
  "supportPairingCodes/123456",
  "supportPairingUsers/pair-user",
  "supportPairingLimits/pair-support",
  "supportPairingRedemptions/pair-support_test-request",
];

for (const documentPath of privatePairingPaths) {
  for (const uid of ["pair-user", "pair-support", null]) {
    const actor = uid || "signed-out account";

    test(`${actor} cannot read ${documentPath}`, async () => {
      await seedSupportLink();

      await env.withSecurityRulesDisabled(async (context) => {
        await setDoc(doc(context.firestore(), documentPath), {
          marker: "private",
        });
      });

      await assertFails(getDoc(reference(uid, documentPath)));
    });

    test(`${actor} cannot create ${documentPath}`, async () => {
      await seedSupportLink();

      await assertFails(
        setDoc(reference(uid, documentPath), {
          marker: "forged",
        })
      );
    });

    test(`${actor} cannot update ${documentPath}`, async () => {
      await seedSupportLink();

      await env.withSecurityRulesDisabled(async (context) => {
        await setDoc(doc(context.firestore(), documentPath), {
          marker: "private",
        });
      });

      await assertFails(
        updateDoc(reference(uid, documentPath), {
          marker: "changed",
        })
      );
    });

    test(`${actor} cannot delete ${documentPath}`, async () => {
      await seedSupportLink();

      await env.withSecurityRulesDisabled(async (context) => {
        await setDoc(doc(context.firestore(), documentPath), {
          marker: "private",
        });
      });

      await assertFails(deleteDoc(reference(uid, documentPath)));
    });
  }
}
// ---------------------------------------------------------
// Trusted contact linking: only Cloud Functions set linkedUserId
// ---------------------------------------------------------

const linkedContactPath = "users/owner/trustedContacts/linked";
const plainContactPath = "users/owner/trustedContacts/plain";

async function seedContacts() {
  await env.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    // As if set by linkTrustedContact or by hand in the console.
    await setDoc(doc(db, linkedContactPath), {
      name: "Linked", email: "friend@example.com", linkedUserId: "friend",
      emergencyContact: true, emergencyInAppOptIn: false,
    });
    await setDoc(doc(db, plainContactPath), {name: "Plain", email: "plain@example.com"});
  });
}

test("owner can create a contact without linkedUserId", async () => {
  await assertSucceeds(setDoc(reference("owner", "users/owner/trustedContacts/new"),
    {name: "New", email: "new@example.com"}));
});

test("owner can create a contact with linkedUserId null (older app builds)", async () => {
  await assertSucceeds(setDoc(reference("owner", "users/owner/trustedContacts/new"),
    {name: "New", linkedUserId: null}));
});

test("owner cannot create a contact that is already linked", async () => {
  await assertFails(setDoc(reference("owner", "users/owner/trustedContacts/new"),
    {name: "New", linkedUserId: "friend"}));
});

test("owner can still edit a linked contact's normal fields", async () => {
  await seedContacts();
  await assertSucceeds(updateDoc(reference("owner", linkedContactPath),
    {name: "Renamed", email: "friend2@example.com", privateNotes: "note"}));
  const after = await getDoc(reference("owner", linkedContactPath));
  if (after.get("linkedUserId") !== "friend") throw new Error("link was lost");
});

test("owner can turn on in-app delivery for a linked contact", async () => {
  await seedContacts();
  await assertSucceeds(updateDoc(reference("owner", linkedContactPath), {emergencyInAppOptIn: true}));
});

test("a merge save that omits linkedUserId keeps the link", async () => {
  await seedContacts();
  await assertSucceeds(setDoc(reference("owner", linkedContactPath),
    {name: "Linked", phoneNumber: "+17805550100"}, {merge: true}));
});

test("owner cannot point linkedUserId at another account", async () => {
  await seedContacts();
  await assertFails(updateDoc(reference("owner", linkedContactPath), {linkedUserId: "stranger"}));
});

test("owner cannot clear linkedUserId", async () => {
  await seedContacts();
  await assertFails(updateDoc(reference("owner", linkedContactPath), {linkedUserId: null}));
  await assertFails(updateDoc(reference("owner", linkedContactPath), {linkedUserId: deleteField()}));
});

test("owner cannot overwrite a linked contact without its link", async () => {
  await seedContacts();
  await assertFails(setDoc(reference("owner", linkedContactPath), {name: "Linked"}));
});

test("owner cannot add linkedUserId to an unlinked contact", async () => {
  await seedContacts();
  await assertFails(updateDoc(reference("owner", plainContactPath), {linkedUserId: "friend"}));
  await assertFails(setDoc(reference("owner", plainContactPath), {linkedUserId: "friend"}, {merge: true}));
});

test("the linked account can still read the contact, others cannot", async () => {
  await seedContacts();
  await assertSucceeds(getDoc(reference("friend", linkedContactPath)));
  await assertFails(getDoc(reference("stranger", linkedContactPath)));
  await assertFails(getDoc(reference("friend", plainContactPath)));
});

test("owner can delete a linked contact", async () => {
  await seedContacts();
  await assertSucceeds(deleteDoc(reference("owner", linkedContactPath)));
});

test("link attempt counters are server-only", async () => {
  await env.withSecurityRulesDisabled(async (context) => {
    await setDoc(doc(context.firestore(), "contactLinkLimits/owner"), {count: 1});
  });
  await assertFails(getDoc(reference("owner", "contactLinkLimits/owner")));
  await assertFails(setDoc(reference("owner", "contactLinkLimits/owner"), {count: 0}));
});

// ---------------------------------------------------------
// E3a: per-recipient timeline and the owner's alert history
// ---------------------------------------------------------

const timelineDoc = (uid) => `${eventPath}/recipients/${uid}`;

async function seedTimeline() {
  await env.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    for (const uid of ["recipient", "recipient2"]) {
      await setDoc(doc(db, timelineDoc(uid)), {recipientUid: uid, deliveredAt: Timestamp.fromMillis(1000),
        pushStatus: "sent", pushedAt: Timestamp.fromMillis(1000), seenAt: null, response: null,
        respondedAt: null, updatedAt: Timestamp.fromMillis(1000)});
    }
  });
}
const timelineCollection = (uid) => collection(database(uid), eventPath, "recipients");

test("sender reads and lists every recipient's timeline", async () => {
  await seedTimeline();
  await assertSucceeds(getDoc(reference("sender", timelineDoc("recipient"))));
  await assertSucceeds(getDoc(reference("sender", timelineDoc("recipient2"))));
  const all = await assertSucceeds(getDocs(timelineCollection("sender")));
  if (all.size !== 2) throw new Error(`expected 2 timeline docs, got ${all.size}`);
});

test("a recipient reads only their own timeline doc", async () => {
  await seedTimeline();
  await assertSucceeds(getDoc(reference("recipient", timelineDoc("recipient"))));
  await assertFails(getDoc(reference("recipient", timelineDoc("recipient2"))));
  await assertFails(getDocs(timelineCollection("recipient")));
});

test("others can't read timeline docs", async () => {
  await seedTimeline();
  await assertFails(getDoc(reference("stranger", timelineDoc("recipient"))));
  await assertFails(getDocs(timelineCollection("stranger")));
  await assertFails(getDoc(reference(null, timelineDoc("recipient"))));
});

test("no client can write timeline docs", async () => {
  await seedTimeline();
  for (const uid of ["sender", "recipient"]) {
    await assertFails(setDoc(reference(uid, timelineDoc("recipient")), {recipientUid: "recipient", seenAt: serverTimestamp()}));
    await assertFails(updateDoc(reference(uid, timelineDoc("recipient")), {response: "on_my_way"}));
    await assertFails(deleteDoc(reference(uid, timelineDoc("recipient"))));
    await assertFails(setDoc(reference(uid, `${eventPath}/recipients/new`), {recipientUid: "new"}));
  }
});

test("server-only rate-limit docs under an event can't be read", async () => {
  await env.withSecurityRulesDisabled(async (context) => {
    await setDoc(doc(context.firestore(), `${eventPath}/responseLimits/recipient`), {count: 3});
  });
  for (const uid of ["sender", "recipient"]) {
    await assertFails(getDoc(reference(uid, `${eventPath}/responseLimits/recipient`)));
  }
});

test("owner lists their own events, newest first", async () => {
  await env.withSecurityRulesDisabled(async (context) => {
    await setDoc(doc(context.firestore(), "emergencyEvents/other-owner"),
      {ownerId: "someoneElse", recipientIds: ["sender"], triggerType: "emergency_button",
        status: "active", startedAt: Timestamp.fromMillis(5000)});
  });
  const history = await assertSucceeds(getDocs(query(collection(database("sender"), "emergencyEvents"),
    where("ownerId", "==", "sender"), orderBy("startedAt", "desc"))));
  if (history.size !== 2 || history.docs.some((d) => d.get("ownerId") !== "sender")) {
    throw new Error("history should hold exactly the sender's two events");
  }
});

test("listing events without the owner filter is denied", async () => {
  await assertFails(getDocs(collection(database("sender"), "emergencyEvents")));
  await assertFails(getDocs(query(collection(database("sender"), "emergencyEvents"),
    where("ownerId", "==", "someoneElse"))));
  await assertFails(getDocs(query(collection(database("recipient"), "emergencyEvents"),
    where("recipientIds", "array-contains", "recipient"))));
});

test("a recipient can still get an event by id", async () => {
  await assertSucceeds(getDoc(reference("recipient", eventPath)));
});

test("recipient cannot change the sender name on a notification", async () => {
  await env.withSecurityRulesDisabled(async (context) => {
    await updateDoc(doc(context.firestore(), noticePath), {senderName: "Sam"});
  });
  await assertFails(updateDoc(reference("recipient", noticePath), {senderName: "Someone else"}));
  await assertFails(updateDoc(reference("recipient", noticePath), {read: true, senderName: "X"}));
  await assertSucceeds(updateDoc(reference("recipient", noticePath), {read: true}));
});

// REMINDERS: nextReminderAt, remindersSentAt, unansweredAt, testReminders (on
// the event) and remindedAt (on the inbox record) are written only by the backend.

const reminderTime = Timestamp.fromMillis(2000);
const reminderFields = {nextReminderAt: reminderTime, remindersSentAt: [reminderTime],
  unansweredAt: reminderTime, testReminders: true};

async function seedReminders() {
  await env.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    for (const path of [eventPath, voicePath]) await updateDoc(doc(db, path), reminderFields);
    await updateDoc(doc(db, noticePath), {remindedAt: reminderTime});
    await setDoc(doc(db, "locationShares/sender"), {ownerId: "sender", active: true, recipientIds: ["recipient"]});
    await setDoc(doc(db, "users/admin"), {role: "admin", accountStatus: "active"});
  });
}

test("sender and recipient can read an event with reminders, and the recipient their reminder time", async () => {
  await seedReminders();
  for (const uid of ["sender", "recipient"]) {
    const event = await assertSucceeds(getDoc(reference(uid, eventPath)));
    if (event.get("remindersSentAt").length !== 1) throw new Error("The reminder times weren't returned.");
  }
  const notice = await assertSucceeds(getDoc(reference("recipient", noticePath)));
  if (!notice.get("remindedAt")) throw new Error("The reminder time wasn't returned.");
  await assertFails(getDoc(reference("sender", noticePath)));
  await assertFails(getDoc(reference("admin", eventPath)));
});

for (const [field, value] of Object.entries(reminderFields)) {
  test(`no app can add, change or remove ${field}`, async () => {
    for (const seeded of [false, true]) {
      if (seeded) await seedReminders();
      for (const uid of ["sender", "recipient", "stranger", "admin", null]) {
        for (const path of [eventPath, voicePath]) {
          const ref = reference(uid, path);
          await assertFails(updateDoc(ref, {[field]: field === "testReminders" ? false : Timestamp.fromMillis(9000)}));
          await assertFails(updateDoc(ref, {[field]: deleteField()}));
          // Not together with the one change a sender may make, either.
          await assertFails(updateDoc(ref, {status: "cancelled", updatedAt: serverTimestamp(), [field]: deleteField(),
            ...(seeded ? {} : {[field]: value})}));
        }
      }
    }
  });
}

test("an app's own voice event can't include reminder fields", async () => {
  await seedReminders();
  const event = {ownerId: "sender", recipientIds: ["recipient"], triggerType: "voice_duress", status: "active",
    startedAt: serverTimestamp(), updatedAt: serverTimestamp()};
  for (const [field, value] of Object.entries(reminderFields)) {
    await assertFails(setDoc(reference("sender", `emergencyEvents/with-${field}`), {...event, [field]: value}));
  }
  // Proves the fields are what's refused.
  await assertSucceeds(setDoc(reference("sender", "emergencyEvents/without"), event));
});

test("a voice event with reminders can still be cancelled", async () => {
  await seedReminders();
  await assertSucceeds(cancel("sender", voicePath));
});

test("no app can write remindedAt", async () => {
  for (const seeded of [false, true]) {
    if (seeded) await seedReminders();
    for (const uid of ["recipient", "sender", "stranger", null]) {
      const ref = reference(uid, noticePath);
      await assertFails(updateDoc(ref, {remindedAt: Timestamp.fromMillis(9000)}));
      await assertFails(updateDoc(ref, {read: true, remindedAt: Timestamp.fromMillis(9000)}));
      if (seeded) await assertFails(updateDoc(ref, {remindedAt: deleteField()}));
    }
  }
  await assertSucceeds(updateDoc(reference("recipient", noticePath), {read: true}));
});

test("the list of test accounts is server-only", async () => {
  await env.withSecurityRulesDisabled(async (context) => {
    await setDoc(doc(context.firestore(), "emergencyTestAccounts/sender"), {});
    await setDoc(doc(context.firestore(), "users/admin"), {role: "admin", accountStatus: "active"});
  });
  for (const uid of ["sender", "stranger", "admin", null]) {
    await assertFails(getDoc(reference(uid, "emergencyTestAccounts/sender")));
    await assertFails(getDocs(collection(database(uid), "emergencyTestAccounts")));
    await assertFails(setDoc(reference(uid, `emergencyTestAccounts/${uid ?? "x"}`), {}));
    await assertFails(deleteDoc(reference(uid, "emergencyTestAccounts/sender")));
  }
});
