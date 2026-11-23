
import type { CSSProperties } from "react";

type HeaderProps = {
  title: string;
  adminEmail?: string;
};

export default function Header({
  title,
  adminEmail,
}: HeaderProps) {
  const headerStyle: CSSProperties = {
    height: 80,
    background: "#FFFAF7",
    borderBottom: "1px solid #EADDD7",
    padding: "0 32px",
    display: "flex",
    justifyContent: "space-between",
    alignItems: "center",
    boxSizing: "border-box",
  };

  return (
    <header style={headerStyle}>
      <div>
        <h1
          style={{
            margin: 0,
            color: "#173B36",
            fontSize: 24,
            fontWeight: 700,
          }}
        >
          {title}
        </h1>

        <p
          style={{
            margin: "5px 0 0",
            fontSize: 13,
            color: "#777",
          }}
        >
          Amica Administration Portal
        </p>
      </div>

      <div
        style={{
          display: "flex",
          alignItems: "center",
          gap: 12,
        }}
      >
        <div
          style={{
            width: 40,
            height: 40,
            borderRadius: "50%",
            background: "#F7E9E4",
            color: "#173B36",
            display: "grid",
            placeItems: "center",
            fontWeight: 700,
          }}
        >
          {adminEmail?.charAt(0).toUpperCase() || "A"}
        </div>

        <div>
          <p
            style={{
              margin: 0,
              fontSize: 13,
              fontWeight: 600,
              color: "#173B36",
            }}
          >
            Administrator
          </p>

          <p
            style={{
              margin: "3px 0 0",
              fontSize: 12,
              color: "#777",
            }}
          >
            {adminEmail || "Admin Account"}
          </p>
        </div>
      </div>
    </header>
  );
}

