
import { useCallback, useEffect, useRef, useState, type FormEvent } from "react";

import {
  browserSessionPersistence,
  onAuthStateChanged,
  setPersistence,
  signInWithEmailAndPassword,
  signOut,
} from "firebase/auth";

import { httpsCallable } from "firebase/functions";

import { auth, functions } from "./lib/firebase";
import { watchAdminInactivity } from "./lib/adminInactivity";
import DashboardPage from "./pages/DashboardPage";

import "./App.css";

type AuthStatus = "checking" | "loggedOut" | "authorized";

export default function App() {
  const [status, setStatus] = useState<AuthStatus>("checking");
  const authCheck = useRef(0);
  const logoutState = useRef<"pending" | "failed" | null>(null);

  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");

  const [error, setError] = useState("");
  const [loading, setLoading] = useState(false);
  const [logoutPending, setLogoutPending] = useState(false);
  const [logoutFailed, setLogoutFailed] = useState(false);

  const handleLogout = useCallback(async (message = "") => {
    if (logoutState.current === "pending") return;
    logoutState.current = "pending";
    authCheck.current++;
    setStatus("loggedOut");
    setPassword("");
    setError(message);
    setLogoutPending(true);

    try {
      await signOut(auth);
      logoutState.current = null;
      setLogoutFailed(false);
    } catch (err) {
      console.error("Logout failed:", err);
      logoutState.current = "failed";
      setError("Unable to sign out. Please try again.");
      setLogoutFailed(true);
    } finally {
      setLogoutPending(false);
    }
  }, []);

  useEffect(() => {
    let observing = true;
    const unsubscribe = onAuthStateChanged(
      auth,
      async (user) => {
        if (!observing) return;
        const checkId = ++authCheck.current;

        if (!user) {
          setStatus("loggedOut");
          return;
        }
        if (logoutState.current) return;

        setStatus("checking");
        setError("");

        try {
          // Firebase Cloud Function verifies that
          // the signed-in user is an active administrator.
          const checkAdmin = httpsCallable(
            functions,
            "getAdminDashboardStats"
          );

          await checkAdmin({});

          if (!observing || checkId !== authCheck.current) return;

          setStatus("authorized");
        } catch (err) {
          console.error(
            "Admin authorization failed:",
            err
          );

          if (!observing || checkId !== authCheck.current) return;
          await handleLogout("An active administrator account is required.");
        }
      }
    );

    return () => {
      observing = false;
      unsubscribe();
    };
  }, [handleLogout]);

  useEffect(() => {
    if (status !== "authorized") return;
    return watchAdminInactivity(document, () => {
      void handleLogout("Signed out after 15 minutes of inactivity.");
    });
  }, [status, handleLogout]);

  async function handleLogin(
    e: FormEvent<HTMLFormElement>
  ) {
    e.preventDefault();
    if (loading || logoutState.current) return;

    setError("");
    setLoading(true);

    try {
      // Firebase can initialize in memory when session storage is unavailable.
      // Verify it is writable before sending credentials to Firebase.
      const storage = window.sessionStorage;
      const probe = "amica-admin:session-check";
      storage.setItem(probe, "1");
      storage.removeItem(probe);
      await setPersistence(auth, browserSessionPersistence);
    } catch (err) {
      console.error("Session persistence configuration failed:", err);
      setPassword("");
      setError("Unable to start a browser session. Enable session storage and try again.");
      setLoading(false);
      return;
    }

    try {
      await signInWithEmailAndPassword(
        auth,
        email,
        password
      );

      setPassword("");

      // onAuthStateChanged will verify admin access
      // and display the dashboard automatically.
    } catch (err) {
      console.error("Login failed:", err);

      setError(
        "Unable to sign in. Check your credentials."
      );
    } finally {
      setLoading(false);
    }
  }

  if (status === "checking") {
    return (
      <main className="auth-loading">
        <p>Verifying administrator access...</p>
      </main>
    );
  }

  if (status === "authorized") {
    return (
      <DashboardPage onLogout={() => handleLogout()} />
    );
  }

  return (
    <main className="login-page">
      <form
        className="login-card"
        onSubmit={handleLogin}
      >
        <div className="login-brand">
          Amica
        </div>

        <p className="login-tagline">
          YOUR SAFE FRIEND
        </p>

        <h1>Admin Portal</h1>

        <p className="login-description">
          Sign in to manage the Amica platform.
        </p>

        <label htmlFor="email">
          Email Address
        </label>

        <input
          id="email"
          type="email"
          placeholder="Enter your email"
          autoComplete="email"
          value={email}
          onChange={(e) => setEmail(e.target.value)}
          required
        />

        <label htmlFor="password">
          Password
        </label>

        <input
          id="password"
          type="password"
          placeholder="Enter your password"
          autoComplete="current-password"
          value={password}
          onChange={(e) => setPassword(e.target.value)}
          required
        />

        {error && (
          <p
            className="login-error"
            role="alert"
          >
            {error}
          </p>
        )}

        {logoutFailed ? (
          <button className="login-button" type="button" disabled={logoutPending}
            onClick={() => void handleLogout()}>
            Retry sign out
          </button>
        ) : <button
          className="login-button"
          type="submit"
          disabled={loading || logoutPending}
        >
          {loading ? "Signing in..." : "Sign In"}
        </button>}

        <p className="login-footer">
          Authorized administrators only
        </p>
      </form>
    </main>
  );
}
