export default function StatCard({ title, value, description, accentColor }: {
  title: string;
  value: number | string;
  description?: string;
  accentColor?: string;
}) {
  return (
    <div className="admin-panel admin-metric">
      <h3>{title}</h3>
      <p className="admin-metric-value" style={{ color: accentColor }}>{value}</p>
      {description && <p className="admin-meta">{description}</p>}
    </div>
  );
}
