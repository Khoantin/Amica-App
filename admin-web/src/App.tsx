
import { useEffect, useState, type FormEvent } from "react";

import {
  onAuthStateChanged,
  signInWithEmailAndPassword,
  signOut,
  type User,
} from "firebase/auth";

import { httpsCallable } from "firebase/functions";

import { auth, functions } from "./lib/firebase";
import DashboardPage from "./pages/DashboardPage";

import "./App.css";

type AuthStatus = "checking" | "loggedOut" | "authorized";

export default function App() {
  const [status, setStatus] = useState<AuthStatus>("checking");
  const [admin, setAdmin] = useState<User | null>(null);

  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");

  const [error, setError] = useState("");
  const [loading, setLoading] = useState(false);

  useEffect(() => {
    let currentCheck = 0;

    const unsubscribe = onAuthStateChanged(
      auth,
      async (user) => {
        const checkId = ++currentCheck;

        if (!user) {
          setAdmin(null);
          setStatus("loggedOut");
          return;
        }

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

          if (checkId !== currentCheck) return;

          setAdmin(user);
          setStatus("authorized");
        } catch (err) {
          console.error(
            "Admin authorization failed:",
            err
          );

          if (checkId !== currentCheck) return;

          setAdmin(null);
          setStatus("loggedOut");

          setError(
            "An active administrator account is required."
          );

          await signOut(auth);
        }
      }
    );

    return () => {
      currentCheck++;
      unsubscribe();
    };
  }, []);

  async function handleLogin(
    e: FormEvent<HTMLFormElement>
  ) {
    e.preventDefault();

    setError("");
    setLoading(true);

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

  async function handleLogout() {
    setAdmin(null);
    setStatus("loggedOut");
    setPassword("");
    setError("");

    try {
      await signOut(auth);
    } catch (err) {
      console.error("Logout failed:", err);
      setError("Unable to sign out. Please try again.");
    }
  }

  if (status === "checking") {
    return (
      <main className="auth-loading">
        <p>Verifying administrator access...</p>
      </main>
    );
  }

  if (status === "authorized" && admin) {
    return (
      <DashboardPage onLogout={handleLogout} />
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

        <button
          className="login-button"
          type="submit"
          disabled={loading}
        >
          {loading ? "Signing in..." : "Sign In"}
        </button>

        <p className="login-footer">
          Authorized administrators only
        </p>
      </form>
    </main>
  );
}
