// Small CSS bar chart (no chart library). One horizontal bar per entry, so long labels and
// values still fit on a 360 px phone screen. Every bar also shows its value as text.
export default function BarChart({ data, formatValue = (v) => String(v), label = 'Bar chart' }) {
  const rows = Array.isArray(data) ? data : [];
  const max = rows.reduce((m, d) => Math.max(m, Number(d.value) || 0), 0);
  return (
    <ul className="bar-chart" aria-label={label}>
      {rows.map((d, i) => {
        const value = Number(d.value) || 0;
        const pct = max > 0 ? Math.max(0, Math.min(100, (value / max) * 100)) : 0;
        return (
          <li key={d.key ?? i} className="bar-row">
            <span className="bar-label">{d.label}</span>
            <span className="bar-track" aria-hidden="true">
              <span className="bar-fill" style={{ width: pct + '%' }} />
            </span>
            <span className="bar-value">{formatValue(value)}</span>
          </li>
        );
      })}
    </ul>
  );
}
