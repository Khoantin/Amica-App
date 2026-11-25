import { lazy, Suspense, useEffect, useLayoutEffect, useRef, useState } from "react";
import { FirebaseError } from "firebase/app";
import { httpsCallable } from "firebase/functions";
import { functions } from "../lib/firebase";
import Header from "../components/Header";
import Sidebar, { type AdminSection } from "../components/Sidebar";
import SectionBoundary from "../components/SectionBoundary";
import StatCard from "../components/StatCard";
import "../Portal.css";

const sections = {
  accounts: lazy(() => import("./AccountsPage")),
  emergencies: lazy(() => import("./EmergenciesPage")),
  resources: lazy(() => import("./RegionalResourcesPage")),
  guides: lazy(() => import("./EmergencyGuidesPage")),
  support: lazy(() => import("./SupportManagementPage")),
};

const titles: Record<AdminSection, string> = {
  dashboard: "Dashboard",
  accounts: "Account Management",
  emergencies: "Emergency Management",
  resources: "Regional Resources",
  guides: "Emergency Guides",
  support: "Support Management",
};

type DashboardStats = {
  totalAccounts: number;
  roles: { user: number; support: number; admin: number; other: number };
  statuses: { active: number; inactive: number; suspended: number; disabled: number; other: number };
  generatedAtMillis: number;
};

const getStats = httpsCallable<Record<string, never>, DashboardStats>(
  functions, "getAdminDashboardStats"
);

export default function DashboardPage({ onLogout }: { onLogout: () => void | Promise<void> }) {
  const [activePage, setActivePage] = useState<AdminSection>("dashboard");
  const headingRef = useRef<HTMLHeadingElement>(null);
  const keepMenuFocus = useRef(false);
  const [stats, setStats] = useState<DashboardStats | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [attempt, setAttempt] = useState(0);
  const Section = activePage === "dashboard" ? null : sections[activePage];

  useLayoutEffect(() => {
    if (!keepMenuFocus.current) headingRef.current?.focus({ preventScroll: true });
    keepMenuFocus.current = false;
  }, [activePage]);

  useEffect(() => {
    let current = true;
    getStats({}).then(({ data }) => {
      if (!current) return;
      setStats(data);
      setLoading(false);
    }, (failure: unknown) => {
      if (!current) return;
      setError(failure instanceof FirebaseError && failure.code === "functions/permission-denied"
        ? "An active administrator account is required."
        : "Unable to load dashboard statistics. Please try again.");
      setLoading(false);
    });
    return () => { current = false; };
  }, [attempt]);

  function navigate(page: AdminSection, source?: "drawer") {
    if (page === activePage) {
      if (source !== "drawer") headingRef.current?.focus();
    } else {
      keepMenuFocus.current = source === "drawer";
      setActivePage(page);
      window.scrollTo(0, 0);
    }
  }

  return (
    <div className="admin-shell">
      <a href="#admin-content" className="admin-skip">Skip to content</a>
      <Sidebar activePage={activePage} onNavigate={navigate} onLogout={() => void onLogout()} />
      <div className="admin-main">
        <Header title={titles[activePage]} headingRef={headingRef} />
        <div id="admin-content" tabIndex={-1}>
          {Section ? (
            <SectionBoundary key={activePage}>
              <Suspense fallback={<main className="admin-page"><p className="admin-panel" role="status">Loading {titles[activePage]}…</p></main>}>
                <Section />
              </Suspense>
            </SectionBoundary>
          ) : (
            <main className="admin-page">
              <div className="admin-page-heading">
                <h2>Account overview</h2>
                <p>Monitor account activity and access across Amica.</p>
              </div>
              {loading ? <p className="admin-panel" role="status">Loading dashboard statistics…</p>
                : error ? (
                  <div className="admin-panel admin-stack">
                    <p className="admin-error" role="alert">{error}</p>
                    <div><button className="admin-button" type="button" onClick={() => {
                      setLoading(true);
                      setError("");
                      setAttempt((value) => value + 1);
                    }}>Try again</button></div>
                  </div>
                ) : stats && <DashboardOverview stats={stats} />}
            </main>
          )}
        </div>
      </div>
    </div>
  );
}

function DashboardOverview({ stats }: { stats: DashboardStats }) {
  const groups = [
    {
      title: "Accounts by role",
      rows: [
        ["Personal users", stats.roles.user],
        ["Support users", stats.roles.support],
        ["Administrators", stats.roles.admin],
        ["Other", stats.roles.other],
      ],
    },
    {
      title: "Account status",
      rows: [
        ["Active", stats.statuses.active],
        ["Inactive", stats.statuses.inactive],
        ["Suspended", stats.statuses.suspended],
        ["Disabled", stats.statuses.disabled],
        ["Other", stats.statuses.other],
      ],
    },
  ];

  return (
    <div className="admin-stack">
      <section className="admin-metrics" aria-label="Account statistics">
        <StatCard title="Total accounts" value={stats.totalAccounts} description="All registered accounts" />
        <StatCard title="Active accounts" value={stats.statuses.active} description="Currently active accounts" />
        <StatCard title="Support accounts" value={stats.roles.support} description="Registered support accounts" />
        <StatCard title="Suspended accounts" value={stats.statuses.suspended} description="Accounts currently suspended" />
      </section>
      <div className="admin-overview-grid">
        {groups.map(({ title, rows }) => (
          <section className="admin-panel" key={title}>
            <h3>{title}</h3>
            <dl className="admin-breakdown">
              {rows.map(([label, value]) => (
                <div key={label}><dt>{label}</dt><dd>{value}</dd></div>
              ))}
            </dl>
          </section>
        ))}
      </div>
      <p className="admin-meta">Last updated {new Date(stats.generatedAtMillis).toLocaleString()}</p>
    </div>
  );
}
