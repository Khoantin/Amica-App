# Amica Admin Portal

The Amica Admin Portal is a React and TypeScript application for authorized administrators. It provides a dashboard, account management, emergency statistics, regional resources, emergency guides, and support conversations.

## Prerequisites

- Node.js 22.18 or later in the Node 22 release line and npm.
- The Firebase web app configuration for an authorized development or test project.
- A Firebase Authentication account with the Email/Password sign-in provider enabled for that project.

## Install and configure

From the repository root, install the portal dependencies.

```sh
cd admin-web
npm ci
```

Create `.env.local` inside `admin-web` using the web app configuration for your Firebase project. Define these variables.

- `VITE_FIREBASE_API_KEY`
- `VITE_FIREBASE_AUTH_DOMAIN`
- `VITE_FIREBASE_PROJECT_ID`
- `VITE_FIREBASE_STORAGE_BUCKET`
- `VITE_FIREBASE_MESSAGING_SENDER_ID`
- `VITE_FIREBASE_APP_ID`

Vite bundles these variables into the browser application. Keep service account credentials and private keys out of the file.

## Run the portal

```sh
npm run dev
```

Open the local URL printed by Vite. Build the production files in `dist/` and optionally preview them locally.

```sh
npm run build
npm run preview
```

## Run tests and lint

From `admin-web`, run the portal unit tests and ESLint.

```sh
npm test
npm run lint
```

From the repository root, run the backend unit tests.

```sh
node --test functions/*.test.js
```

The backend unit tests use local test doubles. Firestore rules tests require the local Firebase emulator and the dependencies in `tests/firestore`.

## Authentication and backend

The portal signs in with Firebase Email/Password and keeps authentication in browser session storage. It signs out after 15 minutes without user activity. To access the portal, the signed-in account must have a corresponding Firestore `users/{uid}` profile with `role: "admin"` and `accountStatus: "active"`. The `getAdminDashboardStats` callable verifies that access before the dashboard opens.

The portal uses the repository's existing Firebase callable functions in `us-central1` and the project's Firestore security rules. It reads staff conversation and message updates through Firestore. Running Vite or building the portal does not provision or deploy Firebase resources. Use a development or test project for local verification because portal actions target the Firebase project configured in `.env.local`.
