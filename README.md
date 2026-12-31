<div align="center">

# Amica

**A weather app on the outside. A safety app inside.**

[📖 User Manual](docs/Amica-User-Manual_FINAL.pdf) · [Features](#main-features) · [Setup](#getting-started) · [Team](#team)

<img src="docs/images/hero.png" alt="Amica's weather cover, home screen and emergency tools" width="650">

</div>

## Overview

Amica is an Android app for people experiencing violence. It gives discreet access to emergency help, trusted people and private safety records, hidden behind an everyday cover app. Only the owner can unlock it; anyone else just sees the weather.

| Who it's for | What they can do |
|---|---|
| **People seeking safety** | Keep private records, reach trusted people, find local help and send alerts |
| **Support workers** | Pair with a person, chat, and see only the documents shared with them |
| **Administrators** | Manage accounts, resources and guidance without access to private data |

## Main features

### 🎭 Disguised app
- Opens as a working weather app, or an idle gem-mining game, with a matching icon and name
- Hidden entry plus a 4-digit passcode, with failed attempts logged
- Quick Exit on every private screen, auto-exit and blocked screenshots

### 📍 Live location sharing
Share with up to 10 linked contacts for 15 minutes, 1 hour, 4 hours or until you stop.

<div align="center"><img src="docs/images/location.png" alt="Choosing contacts, live sharing and the contact's view" width="650"></div>

### 💬 Live messaging
Chat in real time with a support worker, send photos and files, and archive or delete conversations from your own view.

<div align="center"><img src="docs/images/messaging.png" alt="Contacts, conversation list and chat with a file" width="650"></div>

### 🚨 Emergency tools
- Alerts by app, text and email
- Silent options: hidden gesture, duress code and voice phrase
- Check-in timer that alerts contacts if you don't respond

### 🗂️ Records and resources
Timestamped notes, safety plan templates, document storage and sharing, and support services in Alberta and British Columbia.

> **In immediate danger, call 911.** Amica does not replace emergency services.

📖 **For step-by-step instructions, [read the User Manual](docs/Amica-User-Manual_FINAL.pdf).**

## Tech stack
Kotlin · Jetpack Compose · Firebase (Authentication, Firestore, Storage, Cloud Functions) · Google Maps

## Team

**Cookie Scrums** (CMPT 395, Fall 2026, D.E.A.L.S.): Kade · Jassi · Rahil · Khoan · Aarchi

### My contributions (Khoan Nguyen)
- **Authentication:** Firebase repositories, account creation, login, logout, password reset and profile display
- **Disguise:** linked the weather app to the main app with a local passcode
- **Messaging:** real-time chat, message status, document uploads and anonymous messaging with support
- **Messaging, with AI assistance:** restored Firebase after a UI change broke the build; added private archive and delete preferences, security rules and tests

---

## Getting started

You need [Android Studio](https://developer.android.com/studio), Git, a Firebase project, and an Android phone or emulator.

1. Clone the repo and open the folder in Android Studio.
   ```
   git clone https://github.com/Khoantin/Amica-App.git
   ```
2. In the Firebase console, enable Email/Password Authentication, Firestore and Storage.
3. Register an Android app with package name `com.example.androidapp` and put its `google-services.json` in `app/`.
4. Add your own Google Maps API key where the project's build files expect it.
5. Let Gradle sync, choose a device and press **Run ▶**.

To open the app from the weather cover, see page 3 of the [User Manual](docs/Amica-User-Manual_FINAL.pdf).

## Technical details

<details>
<summary><b>Administrator features and privacy design</b></summary>

Admins sign in like everyone else and land on the **Admin dashboard**. Every admin action goes through a callable Cloud Function that re-reads the caller's `users/{uid}` profile and requires `role: "admin"` and `accountStatus: "active"`.

| Feature | What it does |
|---|---|
| **Dashboard stats** | Account totals by role and by status (`getAdminDashboardStats`). |
| **Emergency activity** | Anonymous counts: alerts active now, started in the last 7 and 30 days, cancelled (30 days), and the split between emergency button and voice duress (`getAdminEmergencyStats`). It uses `count()` queries only, so no alert is ever read. |
| **Regional resources** | Edit and publish the support listings users see (`listAdminRegionalResources`, `updateAdminRegionalResource`). |
| **Emergency guidance** | Write, review and publish emergency guides (`listEmergencyGuides`, `manageEmergencyGuide`). |
| **Accounts** | List, filter and search accounts. **Suspend**, **Disable** or **Reactivate** an account with a reason. Suspending or disabling also blocks Firebase sign-in (`listAdminAccounts`, `setAccountStatus`). |
| **Roles** | **Make admin** or **Remove admin rights** (back to User or Support), with a reason (`setAccountRole`). |
| **Staff messaging** | Admins and support staff message each other. Support staff see every admin as **"D.E.A.L.S. Administrator"**: messages store only the sender's role, and the sender's uid is kept only in a server-only audit log (`sendStaffMessage`, `markStaffConversationRead`). |

Every account and role change is written to `adminAuditLog`, which no client can read.

### Privacy design

Admins see **counts and published content only**. They can never read a user's location, emergency alerts, trusted contacts, documents or messages. The Firestore rules give the admin role no access to that data, and the admin functions return totals only.

This is proven by `tests/firestore/admin-privacy.rules.test.cjs`. An active admin is denied every get, list and query of a user's profile, contacts, location settings and live location, emergency settings, notifications and events, documents and shares, support links, conversations and messages. The owner, or the contact they chose, can read the same data, so the test proves the rules deny the admin rather than the data being missing.

</details>

<details>
<summary><b>Administrator accounts</b></summary>

Nobody can choose the admin role when signing up. The sign-up flow and `firestore.rules` only allow `user` or `support`. The **first** admin on a new Firebase project has to be set up by hand in the Firebase console. After that, every admin change goes through the app.

#### Creating the first admin on a new Firebase project

1. **Create a normal account.** In the app, sign up the person who will be the first admin. Use a fresh account that has never been linked to a support worker or a user. Admins must not have support connections, and the console doesn't check for them.
2. **Find their user ID.** In the Firebase console, open **Authentication → Users**, find their email and copy the **User UID**.
3. **Make them an admin.** Open **Firestore Database → `users` → that UID** and set these two fields (both are strings):
   - `role`: `"admin"`
   - `accountStatus`: `"active"`

   Leave every other field as it is.
4. **Open the app again.** They need to fully close and reopen the app, or sign out and back in. After unlocking, they'll land on the **Admin dashboard**.

The admin features also need the Cloud Functions, indexes and Firestore rules deployed to the project (see [Deployment](#deployment)).

#### All later admin changes go through the Accounts screen

Once one admin exists, use **Admin dashboard → Accounts** for everything:
- **Make admin**, or **Remove admin rights** (back to User or Support)
- **Suspend**, **Disable** or **Reactivate** an account

Each change asks for a reason and is recorded in the `adminAuditLog` collection. The app also enforces these safety rules:
- an admin can't change their own account
- the last active admin can't be removed or deactivated
- only active accounts can be made admins
- a user or support account with support connections must be unlinked before its role can change
- suspending or disabling an account also blocks Firebase sign-in

**Don't edit `role` or `accountStatus` in the console after the first admin exists.** Console edits skip the audit log and every one of the safety rules above, and they don't update Firebase sign-in. Keep at least two active admins so one can always fix the other's account.

</details>

<details>
<summary><b>Running the tests</b></summary>

**Cloud Functions unit tests** use an in-memory Firestore fake, so they need no emulator:
```
cd functions
node --test *.test.js
```

**Emulator tests** (the Firestore and Storage rules tests and the support-pairing integration test) need the Firebase emulator, which needs **Java on the PATH**. In Git Bash, Android Studio's bundled Java works:
```
export PATH="/c/Program Files/Android/Android Studio/jbr/bin:$PATH"
cd tests/firestore && npm install && cd ../..
```

Run **one rules file at a time**. Every file clears the emulator database before each test, so files that run in parallel wipe each other's data and fail at random:
```
firebase emulators:exec --project demo-deals-rules --config firebase.rules-test.json --only firestore "node --test tests/firestore/admin-privacy.rules.test.cjs"
firebase emulators:exec --project demo-deals-rules --config firebase.rules-test.json --only firestore,storage "node --test tests/firestore/messaging.storage.test.cjs"
firebase emulators:exec --project demo-deals-rules --config firebase.rules-test.json --only firestore "node --test functions/supportPairing.integration.test.cjs"
```
To run them all in one go, add `--test-concurrency=1`:
```
firebase emulators:exec --project demo-deals-rules --config firebase.rules-test.json --only firestore,storage "node --test --test-concurrency=1 tests/firestore/*.test.cjs"
```

**Android:**
```
./gradlew assembleDebug testDebugUnitTest
```

</details>

## Deployment

The main `firebase.json` only configures Cloud Functions.

<details>
<summary><b>Deployment steps</b></summary>

**Admin Cloud Functions** (region `us-central1`):
```
firebase deploy --only functions:getAdminDashboardStats,functions:getAdminEmergencyStats,functions:listAdminRegionalResources,functions:updateAdminRegionalResource,functions:listEmergencyGuides,functions:manageEmergencyGuide,functions:listAdminAccounts,functions:setAccountStatus,functions:setAccountRole,functions:sendStaffMessage,functions:markStaffConversationRead
```

**Composite indexes.** `getAdminEmergencyStats` needs two composite indexes on `emergencyEvents`:
- `status` + `startedAt`
- `triggerType` + `startedAt`

They're defined in `firestore.indexes.json`. That file documents the indexes but isn't wired into `firebase.json`, so `firebase deploy` doesn't create them. Create them once per project, either in the console (**Firestore → Indexes → Composite → Add index**, both fields ascending) or with gcloud:
```
gcloud firestore indexes composite create --project=<project-id> --collection-group=emergencyEvents --query-scope=COLLECTION --field-config=field-path=status,order=ascending --field-config=field-path=startedAt,order=ascending
gcloud firestore indexes composite create --project=<project-id> --collection-group=emergencyEvents --query-scope=COLLECTION --field-config=field-path=triggerType,order=ascending --field-config=field-path=startedAt,order=ascending
```
Until both show **Enabled**, the dashboard shows "Unable to load emergency activity".

**Firestore rules.** Publish `firestore.rules` with the rules-test config:
```
firebase deploy --only firestore:rules --config firebase.rules-test.json
```
To check that the published rules match the repo, open **Firestore → Rules** in the console and compare them with `firestore.rules`.

</details>
