
import { useEffect, useState } from "react";
import { httpsCallable } from "firebase/functions";
import { auth, functions } from "../lib/firebase";

import Sidebar from "../components/Sidebar";
import Header from "../components/Header";
import StatCard from "../components/StatCard";

import AccountsPage from "./AccountsPage";
import EmergenciesPage from "./EmergenciesPage";
import RegionalResourcesPage from "./RegionalResourcesPage";
import EmergencyGuidesPage from "./EmergencyGuidesPage";

type DashboardStats = {
  totalAccounts: number;
  roles: {
    user: number;
    support: number;
    admin: number;
    other: number;
  };
  statuses: {
    active: number;
    inactive: number;
    suspended: number;
    disabled: number;
    other: number;
  };
  generatedAtMillis: number;
};

type DashboardPageProps = {
  onLogout: () => void | Promise<void>;
};

export default function DashboardPage({
  onLogout,
}: DashboardPageProps) {
  const [activePage, setActivePage] = useState("dashboard");

  const [stats, setStats] = useState<DashboardStats | null>(
    null
  );

  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  useEffect(() => {
    let cancelled = false;

    async function loadDashboard() {
      try {
        setLoading(true);
        setError("");

        const getStats = httpsCallable<
          Record<string, never>,
          DashboardStats
        >(
          functions,
          "getAdminDashboardStats"
        );

        const result = await getStats({});

        if (!cancelled) {
          setStats(result.data);
        }
      } catch (err) {
        console.error("Dashboard error:", err);

        if (!cancelled) {
          setError(
            "Unable to load dashboard statistics. " +
            "Please check your permissions and try again."
          );
        }
      } finally {
        if (!cancelled) {
          setLoading(false);
        }
      }
    }

    void loadDashboard();

    return () => {
      cancelled = true;
    };
  }, []);

  const displayValue = (value?: number) => {
    if (loading) return "Loading...";
    if (!stats) return "—";
    return value ?? 0;
  };

  const pageTitles: Record<string, string> = {
    dashboard: "Dashboard",
    accounts: "Account Management",
    emergencies: "Emergency Management",
    resources: "Regional Resources",
    guides: "Emergency Guides",
    support: "Support Management",
  };

  return (
    <div
      className={activePage === "resources" || activePage === "guides" ? "admin-management-layout" : undefined}
      style={{
        display: "flex",
        minHeight: "100vh",
        background: "#FFFAF7",
      }}
    >
      <Sidebar
        activePage={activePage}
        onNavigate={setActivePage}
        onLogout={() => void onLogout()}
      />

      <div style={{ flex: 1, minWidth: 0 }}>
        <Header
          title={pageTitles[activePage] || "Dashboard"}
          adminEmail={auth.currentUser?.email ?? undefined}
        />

        {/* Account Management */}
        {activePage === "accounts" ? (
          <AccountsPage />

        /* Emergency Management */
        ) : activePage === "emergencies" ? (
          <EmergenciesPage />

        ) : activePage === "resources" ? (
          <RegionalResourcesPage />

        ) : activePage === "guides" ? (
          <EmergencyGuidesPage />

        /* Dashboard */
        ) : activePage === "dashboard" ? (
          <main
            style={{
              padding: 32,
              maxWidth: 1440,
              margin: "0 auto",
            }}
          >
            <div style={{ marginBottom: 30 }}>
              <h2
                style={{
                  color: "#173B36",
                  fontSize: 26,
                  marginBottom: 8,
                }}
              >
                Welcome to Amica
              </h2>

              <p
                style={{
                  color: "#75827E",
                  fontSize: 14,
                }}
              >
                Here's an overview of your platform's
                account activity.
              </p>
            </div>

            {error && (
              <div
                role="alert"
                style={{
                  background: "#FFF0EA",
                  border: "1px solid #E8B6A5",
                  color: "#A83C25",
                  padding: 16,
                  borderRadius: 12,
                  marginBottom: 24,
                }}
              >
                {error}
              </div>
            )}

            <section
              aria-label="Account statistics"
              style={{
                display: "grid",
                gridTemplateColumns:
                  "repeat(auto-fit, minmax(220px, 1fr))",
                gap: 20,
                marginBottom: 32,
              }}
            >
              <StatCard
                title="Total Accounts"
                value={displayValue(stats?.totalAccounts)}
                icon="👥"
                description="All registered accounts"
              />

              <StatCard
                title="Active Accounts"
                value={displayValue(stats?.statuses.active)}
                icon="✓"
                description="Currently active accounts"
                accentColor="#28584D"
              />

              <StatCard
                title="Support Accounts"
                value={displayValue(stats?.roles.support)}
                icon="♧"
                description="Registered support accounts"
              />

              <StatCard
                title="Suspended Accounts"
                value={displayValue(
                  stats?.statuses.suspended
                )}
                icon="⚠"
                description="Accounts currently suspended"
                accentColor="#E66B4C"
              />
            </section>

            <section
              style={{
                display: "grid",
                gridTemplateColumns:
                  "repeat(auto-fit, minmax(280px, 1fr))",
                gap: 20,
              }}
            >
              <div style={panelStyle}>
                <h3 style={headingStyle}>
                  Accounts by Role
                </h3>

                <StatsRow
                  label="Personal Users"
                  value={displayValue(stats?.roles.user)}
                />

                <StatsRow
                  label="Support Users"
                  value={displayValue(stats?.roles.support)}
                />

                <StatsRow
                  label="Administrators"
                  value={displayValue(stats?.roles.admin)}
                />

                <StatsRow
                  label="Other"
                  value={displayValue(stats?.roles.other)}
                />
              </div>

              <div style={panelStyle}>
                <h3 style={headingStyle}>
                  Account Status
                </h3>

                <StatsRow
                  label="Active"
                  value={displayValue(stats?.statuses.active)}
                />

                <StatsRow
                  label="Inactive"
                  value={displayValue(
                    stats?.statuses.inactive
                  )}
                />

                <StatsRow
                  label="Suspended"
                  value={displayValue(
                    stats?.statuses.suspended
                  )}
                />

                <StatsRow
                  label="Disabled"
                  value={displayValue(
                    stats?.statuses.disabled
                  )}
                />

                <StatsRow
                  label="Other"
                  value={displayValue(stats?.statuses.other)}
                />
              </div>
            </section>

            <p
              style={{
                marginTop: 24,
                color: "#75827E",
                fontSize: 12,
              }}
            >
              {stats
                ? `Last updated: ${new Date(
                    stats.generatedAtMillis
                  ).toLocaleString()}`
                : "Dashboard statistics not yet available"}
            </p>
          </main>
        ) : (
          /* Other pages under development */
          <main style={{ padding: 32 }}>
            <div style={panelStyle}>
              <h2 style={{ color: "#173B36" }}>
                {pageTitles[activePage] || "Coming Soon"}
              </h2>

              <p style={{ color: "#75827E" }}>
                This feature is currently under development.
              </p>
            </div>
          </main>
        )}
      </div>
    </div>
  );
}

function StatsRow({
  label,
  value,
}: {
  label: string;
  value: number | string;
}) {
  return (
    <div
      style={{
        display: "flex",
        justifyContent: "space-between",
        padding: "14px 0",
        borderBottom: "1px solid #F0E7E2",
        gap: 12,
      }}
    >
      <span style={{ color: "#60716D" }}>
        {label}
      </span>

      <strong style={{ color: "#173B36" }}>
        {value}
      </strong>
    </div>
  );
}

const panelStyle = {
  background: "#FFFFFF",
  padding: 24,
  borderRadius: 16,
  border: "1px solid #EADDD7",
};

const headingStyle = {
  color: "#173B36",
  marginTop: 0,
  marginBottom: 16,
  fontSize: 18,
};

