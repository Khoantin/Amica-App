
import type { CSSProperties } from "react";

type SidebarProps = {
  activePage: string;
  onNavigate: (page: string) => void;
  onLogout: () => void;
};

const menuItems = [
  { id: "dashboard", label: "Dashboard", icon: "▦" },
  { id: "accounts", label: "Accounts", icon: "♙" },
  { id: "emergencies", label: "Emergencies", icon: "⚠" },
  { id: "resources", label: "Regional Resources", icon: "▤" },
  { id: "guides", label: "Emergency Guides", icon: "☷" },
  { id: "support", label: "Support", icon: "☏" },
];

export default function Sidebar({
  activePage,
  onNavigate,
  onLogout,
}: SidebarProps) {
  const sidebarStyle: CSSProperties = {
    width: 250,
    minHeight: "100vh",
    background: "#173B36",
    color: "#FFFFFF",
    padding: "28px 18px",
    boxSizing: "border-box",
    display: "flex",
    flexDirection: "column",
    gap: 28,
  };

  return (
    <aside style={sidebarStyle}>
      <div style={{ padding: "0 12px" }}>
        <h1 style={{ margin: 0, fontSize: 30 }}>
          Amica
        </h1>
        <p style={{
          fontSize: 11,
          letterSpacing: 2,
          color: "#E7B5A5",
        }}>
          YOUR SAFE FRIEND
        </p>
        <p style={{ fontSize: 13, opacity: 0.7 }}>
          Administration Portal
        </p>
      </div>

      <nav aria-label="Admin navigation">
        {menuItems.map((item) => (
          <button
            key={item.id}
            type="button"
            onClick={() => onNavigate(item.id)}
            aria-current={
              activePage === item.id ? "page" : undefined
            }
            style={{
              display: "flex",
              alignItems: "center",
              gap: 14,
              width: "100%",
              padding: "14px 16px",
              marginBottom: 6,
              border: "none",
              borderRadius: 12,
              cursor: "pointer",
              textAlign: "left",
              fontSize: 14,
              color: "#FFFFFF",
              background:
                activePage === item.id
                  ? "#315E56"
                  : "transparent",
            }}
          >
            <span aria-hidden="true">{item.icon}</span>
            {item.label}
          </button>
        ))}
      </nav>

      <div style={{ marginTop: "auto" }}>
        <button
          type="button"
          onClick={onLogout}
          style={{
            width: "100%",
            padding: 14,
            border: "1px solid #72938B",
            borderRadius: 12,
            background: "transparent",
            color: "white",
            cursor: "pointer",
            fontSize: 14,
          }}
        >
          Log Out
        </button>
      </div>
    </aside>
  );
}

