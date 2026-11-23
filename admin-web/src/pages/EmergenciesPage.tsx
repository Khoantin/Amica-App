
import { useEffect, useState } from "react";
import { FirebaseError } from "firebase/app";
import { httpsCallable } from "firebase/functions";
import {
  ResponsiveContainer,
  PieChart,
  Pie,
  Cell,
  Tooltip,
  Legend,
} from "recharts";
import { functions } from "../lib/firebase";
import StatCard from "../components/StatCard";

type EmergencyStats = {
  activeNow: number;
  startedLast7Days: number;
  startedLast30Days: number;
  cancelledLast30Days: number;
  byTrigger: {
    emergency_button: number;
    voice_duress: number;
  };
  generatedAtMillis: number;
};

const COLORS = {
  green: "#173B36",
  mediumGreen: "#315E56",
  peach: "#E7B5A5",
  muted: "#526661",
  red: "#A93E2D",
};

const getEmergencyStats = httpsCallable<
  Record<string, never>,
  EmergencyStats
>(functions, "getAdminEmergencyStats");

export default function EmergenciesPage() {
  const [stats, setStats] = useState<EmergencyStats | null>(null);
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const [error, setError] = useState("");
  const [attempt, setAttempt] = useState(0);

  function refreshStats() {
    setRefreshing(true);
    setError("");
    setAttempt((value) => value + 1);
  }

  useEffect(() => {
    let current = true;
    getEmergencyStats({}).then(({ data }) => {
      if (current) setStats(data);
    }, (failure: unknown) => {
      if (current) {
        setError(failure instanceof FirebaseError && failure.message
          ? failure.message
          : "Unable to load emergency statistics. Please try again.");
      }
    }).finally(() => {
      if (current) {
        setLoading(false);
        setRefreshing(false);
      }
    });
    return () => { current = false; };
  }, [attempt]);

  const cards = [
    {
      label: "Active Emergencies",
      value: stats?.activeNow ?? 0,
      description: "Currently active emergency events",
      color: COLORS.red,
    },
    {
      label: "Last 7 Days",
      value: stats?.startedLast7Days ?? 0,
      description: "Emergencies started in the past week",
      color: COLORS.green,
    },
    {
      label: "Last 30 Days",
      value: stats?.startedLast30Days ?? 0,
      description: "Emergencies started in the past month",
      color: COLORS.green,
    },
    {
      label: "Cancelled",
      value: stats?.cancelledLast30Days ?? 0,
      description: "Recent emergencies now cancelled",
      color: "#934B38",
    },
  ];

  const triggerData = stats
    ? [
        {
          name: "Emergency Button",
          value: stats.byTrigger.emergency_button,
        },
        {
          name: "Voice Duress",
          value: stats.byTrigger.voice_duress,
        },
      ]
    : [];

  const totalTriggers = triggerData.reduce(
    (sum, item) => sum + item.value,
    0
  );

  const percentage = (value: number) =>
    totalTriggers > 0
      ? ((value / totalTriggers) * 100).toFixed(1)
      : "0.0";

  return (
    <main className="admin-page">
      <div className="admin-page-heading">
        <div>
          <h2>Emergency activity</h2>
          <p>Monitor anonymous emergency activity across Amica.</p>
        </div>
        <button type="button" className="admin-primary" onClick={refreshStats} disabled={loading || refreshing}>
          {refreshing ? "Refreshing…" : "Refresh statistics"}
        </button>
      </div>

      {error && <p className="admin-error admin-section-notice" role="alert">{error}</p>}
      {refreshing && <p className="admin-meta" role="status">Refreshing emergency statistics…</p>}

      {loading ? (
        <p role="status">Loading emergency statistics...</p>
      ) : stats ? (
        <>
          <section className="admin-metrics admin-section-notice" aria-label="Emergency statistics">
            {cards.map(({ label, value, description, color }) => (
              <StatCard key={label} title={label} value={value} description={description} accentColor={color} />
            ))}
          </section>

          <section className="admin-panel admin-section-notice" aria-labelledby="emergency-trigger-distribution">
            <h3 id="emergency-trigger-distribution">
              Emergency Trigger Distribution
            </h3>

            <p
              style={{
                color: COLORS.muted,
                fontSize: 13,
                marginBottom: 22,
              }}
            >
              How emergency events were triggered in the
              last 30 days.
            </p>

            {totalTriggers > 0 ? (
              <>
                <div className="admin-chart">
                  <ResponsiveContainer
                    width="100%"
                    height="100%"
                  >
                    <PieChart>
                      <Pie
                        data={triggerData}
                        cx="50%"
                        cy="45%"
                        innerRadius="46%"
                        outerRadius="72%"
                        paddingAngle={4}
                        dataKey="value"
                        nameKey="name"
                        stroke="none"
                      >
                        <Cell fill={COLORS.mediumGreen} />
                        <Cell fill={COLORS.peach} />
                      </Pie>

                      <Tooltip />
                      <Legend verticalAlign="bottom" />
                    </PieChart>
                  </ResponsiveContainer>
                </div>

                <div
                  style={{
                    display: "grid",
                    gridTemplateColumns: "repeat(auto-fit, minmax(min(100%, 125px), 1fr))",
                    gap: 12,
                    marginTop: 10,
                  }}
                >
                  <div
                    style={{
                      background: "#F3F8F5",
                      borderRadius: 12,
                      padding: 16,
                    }}
                  >
                    <p
                      style={{
                        fontSize: 12,
                        margin: "0 0 8px",
                      }}
                    >
                      Emergency Button
                    </p>

                    <strong
                      style={{
                        fontSize: 25,
                        color: COLORS.mediumGreen,
                      }}
                    >
                      {percentage(
                        stats.byTrigger.emergency_button
                      )}%
                    </strong>

                    <p
                      style={{
                        color: COLORS.muted,
                        fontSize: 12,
                        marginBottom: 0,
                      }}
                    >
                      {stats.byTrigger.emergency_button} events
                    </p>
                  </div>

                  <div
                    style={{
                      background: "#FFF1EB",
                      borderRadius: 12,
                      padding: 16,
                    }}
                  >
                    <p
                      style={{
                        fontSize: 12,
                        margin: "0 0 8px",
                      }}
                    >
                      Voice Duress
                    </p>

                    <strong
                      style={{
                        fontSize: 25,
                        color: "#934B38",
                      }}
                    >
                      {percentage(
                        stats.byTrigger.voice_duress
                      )}%
                    </strong>

                    <p
                      style={{
                        color: COLORS.muted,
                        fontSize: 12,
                        marginBottom: 0,
                      }}
                    >
                      {stats.byTrigger.voice_duress} events
                    </p>
                  </div>
                </div>
              </>
            ) : (
              <p style={{ color: COLORS.muted }}>
                No trigger data available.
              </p>
            )}
          </section>

          {/* Privacy and update information */}
          <section className="admin-panel">
            <h3>
              Emergency Activity Overview
            </h3>

            <p
              style={{
                color: COLORS.muted,
                fontSize: 14,
                lineHeight: 1.8,
              }}
            >
              This dashboard displays aggregated emergency
              statistics only. Individual emergency details,
              locations, messages, and personal information
              are not retrieved.
            </p>

            <p
              style={{
                color: COLORS.muted,
                fontSize: 13,
                marginBottom: 0,
              }}
            >
              Last updated:{" "}
              {new Date(
                stats.generatedAtMillis
              ).toLocaleString()}
            </p>
          </section>
        </>
      ) : (
        <p>No emergency statistics are available.</p>
      )}
    </main>
  );
}
