
import type { ReactNode } from "react";

type StatCardProps = {
  title: string;
  value: number | string;
  icon?: ReactNode;
  description?: string;
  accentColor?: string;
};

export default function StatCard({
  title,
  value,
  icon,
  description,
  accentColor = "#173B36",
}: StatCardProps) {
  return (
    <div
      style={{
        background: "#FFFFFF",
        borderRadius: 16,
        padding: 24,
        border: "1px solid #EADDD7",
        boxShadow: "0 4px 14px rgba(0,0,0,0.04)",
        display: "flex",
        flexDirection: "column",
        gap: 14,
        minWidth: 0,
      }}
    >
      <div
        style={{
          display: "flex",
          justifyContent: "space-between",
          alignItems: "center",
          gap: 12,
        }}
      >
        <span
          style={{
            color: "#60716D",
            fontSize: 14,
            fontWeight: 500,
          }}
        >
          {title}
        </span>

        {icon && (
          <div
            style={{
              background: "#F9EFEB",
              borderRadius: 12,
              width: 42,
              height: 42,
              display: "grid",
              placeItems: "center",
              color: accentColor,
              fontSize: 22,
              flexShrink: 0,
            }}
          >
            {icon}
          </div>
        )}
      </div>

      <div
        style={{
          fontSize: 32,
          fontWeight: 700,
          color: accentColor,
        }}
      >
        {value}
      </div>

      {description && (
        <p
          style={{
            margin: 0,
            color: "#75827E",
            fontSize: 12,
          }}
        >
          {description}
        </p>
      )}
    </div>
  );
}

