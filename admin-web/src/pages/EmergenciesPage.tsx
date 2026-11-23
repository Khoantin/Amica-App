
import { useCallback, useEffect, useState } from "react";
import { httpsCallable } from "firebase/functions";
import {
  ResponsiveContainer,
  PieChart,
  Pie,
  Cell,
  Tooltip,
  Legend,
  AreaChart,
  Area,
  CartesianGrid,
  XAxis,
  YAxis,
} from "recharts";
import { functions } from "../lib/firebase";

type EmergencyStats = {
  activeNow: number;
  startedLast7Days: number;
  startedLast30Days: number;
  cancelledLast30Days: number;
  byTrigger: {
    emergency_button: number;
    voice_duress: number;
  };
  dailyActivity?: {
    date: string;
    count: number;
  }[];
  generatedAtMillis: number;
};

const COLORS = {
  green: "#173B36",
  mediumGreen: "#315E56",
  peach: "#E7B5A5",
  muted: "#75827E",
  border: "#EADDD7",
  red: "#D95542",
};

const panelStyle = {
  background: "#FFFFFF",
  border: `1px solid ${COLORS.border}`,
  borderRadius: 16,
  padding: 24,
  minWidth: 0,
  boxShadow: "0 4px 16px rgba(0,0,0,0.03)",
};

const getEmergencyStats = httpsCallable<
  Record<string, never>,
  EmergencyStats
>(functions, "getAdminEmergencyStats");

function formatDay(date: string) {
  return new Date(`${date}T00:00:00Z`).toLocaleDateString(
    "en-US",
    {
      weekday: "short",
      timeZone: "UTC",
    }
  );
}

export default function EmergenciesPage() {
  const [stats, setStats] = useState<EmergencyStats | null>(null);
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const [error, setError] = useState("");

  const loadStats = useCallback(async (refresh = false) => {
    if (refresh) {
      setRefreshing(true);
    } else {
      setLoading(true);
    }

    setError("");

    try {
      const result = await getEmergencyStats({});
      setStats(result.data);
    } catch (err) {
      console.error("Emergency statistics error:", err);
      setError(
        "Unable to load emergency statistics. Please try again."
      );
    } finally {
      setLoading(false);
      setRefreshing(false);
    }
  }, []);

  useEffect(() => {
    void loadStats();
  }, [loadStats]);

  const cards = [
    {
      label: "Active Emergencies",
      value: stats?.activeNow ?? 0,
      description: "Currently active emergency events",
      color: COLORS.red,
      icon: "!",
    },
    {
      label: "Last 7 Days",
      value: stats?.startedLast7Days ?? 0,
      description: "Emergencies started in the past week",
      color: COLORS.green,
      icon: "7",
    },
    {
      label: "Last 30 Days",
      value: stats?.startedLast30Days ?? 0,
      description: "Emergencies started in the past month",
      color: COLORS.green,
      icon: "30",
    },
    {
      label: "Cancelled",
      value: stats?.cancelledLast30Days ?? 0,
      description: "Recent emergencies now cancelled",
      color: "#C97959",
      icon: "×",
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

  const dailyData = (stats?.dailyActivity ?? []).map(
    (item) => ({
      date: item.date,
      day: formatDay(item.date),
      emergencies: item.count,
    })
  );

  const dailyTotal = dailyData.reduce(
    (sum, item) => sum + item.emergencies,
    0
  );

  return (
    <main
      style={{
        padding: 32,
        maxWidth: 1440,
        margin: "0 auto",
        color: COLORS.green,
      }}
    >
      <div
        style={{
          display: "flex",
          justifyContent: "space-between",
          alignItems: "center",
          flexWrap: "wrap",
          gap: 16,
          marginBottom: 30,
        }}
      >
        <div>
          <h2 style={{ margin: "0 0 12px", fontSize: 28 }}>
            Emergency Management
          </h2>
          <p
            style={{
              color: COLORS.muted,
              fontSize: 14,
              margin: 0,
            }}
          >
            Monitor anonymous emergency activity across Amica.
          </p>
        </div>

        <button
          type="button"
          onClick={() => void loadStats(true)}
          disabled={loading || refreshing}
          style={{
            padding: "12px 20px",
            background: COLORS.green,
            color: "#FFFFFF",
            border: "none",
            borderRadius: 10,
            cursor:
              loading || refreshing ? "wait" : "pointer",
            opacity: loading || refreshing ? 0.6 : 1,
          }}
        >
          {refreshing ? "Refreshing..." : "Refresh Statistics"}
        </button>
      </div>

      {error && (
        <div
          role="alert"
          style={{
            padding: 16,
            marginBottom: 24,
            background: "#FFF0EA",
            borderRadius: 12,
            color: "#B42318",
          }}
        >
          {error}
        </div>
      )}

      {loading ? (
        <p role="status">Loading emergency statistics...</p>
      ) : stats ? (
        <>
          {/* Statistics cards */}
          <section
            aria-label="Emergency statistics"
            style={{
              display: "grid",
              gridTemplateColumns:
                "repeat(auto-fit, minmax(210px, 1fr))",
              gap: 20,
              marginBottom: 28,
            }}
          >
            {cards.map((card) => (
              <div key={card.label} style={panelStyle}>
                <div
                  style={{
                    display: "flex",
                    justifyContent: "space-between",
                    alignItems: "center",
                    gap: 10,
                  }}
                >
                  <span
                    style={{
                      fontSize: 14,
                      color: "#526B65",
                    }}
                  >
                    {card.label}
                  </span>

                  <span
                    aria-hidden="true"
                    style={{
                      background: "#FAEFEB",
                      borderRadius: 10,
                      padding: 10,
                      color: card.color,
                      fontWeight: 700,
                    }}
                  >
                    {card.icon}
                  </span>
                </div>

                <h3
                  style={{
                    fontSize: 36,
                    margin: "20px 0 12px",
                    color: card.color,
                  }}
                >
                  {card.value}
                </h3>

                <p
                  style={{
                    fontSize: 13,
                    color: COLORS.muted,
                    margin: 0,
                  }}
                >
                  {card.description}
                </p>
              </div>
            ))}
          </section>

          {/* Two analytics graphs */}
          <section
            aria-label="Emergency analytics charts"
            style={{
              display: "grid",
              gridTemplateColumns:
                "repeat(auto-fit, minmax(min(100%, 350px), 1fr))",
              gap: 20,
              marginBottom: 24,
            }}
          >
            {/* Graph 1: Daily activity */}
            <div style={panelStyle}>
              <h3 style={{ marginTop: 0, fontSize: 20 }}>
                Emergency Activity Trend
              </h3>

              <p
                style={{
                  color: COLORS.muted,
                  fontSize: 13,
                  marginBottom: 22,
                }}
              >
                Daily emergency events over the last 7 UTC
                calendar days, including today.
              </p>

              {dailyData.length > 0 ? (
                <>
                  <div
                    style={{
                      display: "flex",
                      alignItems: "baseline",
                      gap: 10,
                      marginBottom: 18,
                    }}
                  >
                    <strong
                      style={{
                        fontSize: 30,
                        color: COLORS.green,
                      }}
                    >
                      {dailyTotal}
                    </strong>

                    <span
                      style={{
                        fontSize: 13,
                        color: COLORS.muted,
                      }}
                    >
                      emergencies in chart period
                    </span>
                  </div>

                  <div
                    style={{
                      width: "100%",
                      height: 285,
                    }}
                  >
                    <ResponsiveContainer
                      width="100%"
                      height="100%"
                    >
                      <AreaChart
                        data={dailyData}
                        margin={{
                          top: 10,
                          right: 15,
                          left: -20,
                          bottom: 5,
                        }}
                      >
                        <defs>
                          <linearGradient
                            id="emergencyGradient"
                            x1="0"
                            y1="0"
                            x2="0"
                            y2="1"
                          >
                            <stop
                              offset="0%"
                              stopColor={COLORS.mediumGreen}
                              stopOpacity={0.35}
                            />
                            <stop
                              offset="100%"
                              stopColor={COLORS.mediumGreen}
                              stopOpacity={0.02}
                            />
                          </linearGradient>
                        </defs>

                        <CartesianGrid
                          strokeDasharray="3 3"
                          vertical={false}
                          stroke="#EFE7E2"
                        />

                        <XAxis
                          dataKey="day"
                          tick={{
                            fill: COLORS.muted,
                            fontSize: 12,
                          }}
                          axisLine={false}
                          tickLine={false}
                        />

                        <YAxis
                          allowDecimals={false}
                          domain={[0, "auto"]}
                          tick={{
                            fill: COLORS.muted,
                            fontSize: 12,
                          }}
                          axisLine={false}
                          tickLine={false}
                        />

                        <Tooltip
                          labelFormatter={(_, payload) =>
                            payload?.[0]?.payload?.date ??
                            ""
                          }
                          formatter={(value) => [
                            value,
                            "Emergencies",
                          ]}
                        />

                        <Area
                          type="linear"
                          dataKey="emergencies"
                          stroke={COLORS.mediumGreen}
                          strokeWidth={3}
                          fill="url(#emergencyGradient)"
                          dot={{
                            r: 4,
                            fill: COLORS.mediumGreen,
                            stroke: "#FFFFFF",
                            strokeWidth: 2,
                          }}
                          activeDot={{ r: 6 }}
                        />
                      </AreaChart>
                    </ResponsiveContainer>
                  </div>
                </>
              ) : (
                <p style={{ color: COLORS.muted }}>
                  Daily activity data is not available.
                </p>
              )}
            </div>

            {/* Graph 2: Trigger distribution */}
            <div style={panelStyle}>
              <h3 style={{ marginTop: 0, fontSize: 20 }}>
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
                  <div
                    style={{
                      width: "100%",
                      height: 285,
                    }}
                  >
                    <ResponsiveContainer
                      width="100%"
                      height="100%"
                    >
                      <PieChart>
                        <Pie
                          data={triggerData}
                          cx="50%"
                          cy="45%"
                          innerRadius={65}
                          outerRadius={100}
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
                      gridTemplateColumns: "1fr 1fr",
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
                          color: "#C97959",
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
            </div>
          </section>

          {/* Privacy and update information */}
          <section style={panelStyle}>
            <h3 style={{ marginTop: 0, fontSize: 18 }}>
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
