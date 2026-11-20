Test readme for project
Test

## Administrator accounts

Nobody can choose the admin role when signing up. The sign-up flow and `firestore.rules` only allow `user` or `support`. The **first** admin on a new Firebase project has to be set up by hand in the Firebase console. After that, every admin change goes through the app.

### Creating the first admin on a new Firebase project

1. **Create a normal account.** In the app, sign up the person who will be the first admin. Use a fresh account that has never been linked to a support worker or a user. Admins must not have support connections, and the console doesn't check for them.
2. **Find their user ID.** In the Firebase console, open **Authentication → Users**, find their email and copy the **User UID**.
3. **Make them an admin.** Open **Firestore Database → `users` → that UID** and set these two fields (both are strings):
   - `role`: `"admin"`
   - `accountStatus`: `"active"`

   Leave every other field as it is.
4. **Open the app again.** They need to fully close and reopen the app, or sign out and back in. After unlocking, they'll land on the **Admin dashboard**.

The admin features also need the Cloud Functions and Firestore rules deployed to the project:
- `getAdminDashboardStats`
- `listAdminRegionalResources`, `updateAdminRegionalResource`
- `listEmergencyGuides`, `manageEmergencyGuide`
- `listAdminAccounts`, `setAccountStatus`, `setAccountRole`

### All later admin changes go through the Accounts screen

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
