import React, { useMemo, useState } from "react";
import { formatINR, formatMonthLabel } from "../utils/formatters";

/**
 * Lightweight SVG Bar Chart built strictly from actual recorded PaymentTransaction records.
 * Shows successful payment volume grouped by calendar month (latest 6 months with data).
 */
export default function MonthlySpendBarChart({ transactions }) {
  const [hoveredMonth, setHoveredMonth] = useState(null);

  const monthlyData = useMemo(() => {
    if (!transactions || transactions.length === 0) return [];

    const map = new Map();
    for (const tx of transactions) {
      if (!tx.transactionDate) continue;
      const monthKey = String(tx.transactionDate).slice(0, 7);
      if (!/^\d{4}-\d{2}$/.test(monthKey)) continue;

      const current = map.get(monthKey) || {
        monthKey,
        label: formatMonthLabel(monthKey),
        successfulTotal: 0,
        successfulCount: 0,
        otherCount: 0,
      };

      if (tx.transactionStatus === "SUCCESSFUL") {
        current.successfulTotal += Number(tx.amount || 0);
        current.successfulCount += 1;
      } else {
        current.otherCount += 1;
      }
      map.set(monthKey, current);
    }

    return Array.from(map.values())
      .sort((a, b) => a.monthKey.localeCompare(b.monthKey))
      .slice(-6);
  }, [transactions]);

  if (monthlyData.length === 0) {
    return null;
  }

  const maxAmount = Math.max(...monthlyData.map((d) => d.successfulTotal), 1);
  const selected =
    monthlyData.find((d) => d.monthKey === hoveredMonth) ||
    monthlyData[monthlyData.length - 1];

  return (
    <div>
      <div className="bar-chart-meta">
        <div>
          <span className="bar-chart-meta-label">{selected.label} Settled</span>
          <div className="bar-chart-meta-value num">{formatINR(selected.successfulTotal)}</div>
        </div>
        <div className="bar-chart-meta-pills">
          <span className="badge badge-success">{selected.successfulCount} settled</span>
          {selected.otherCount > 0 && (
            <span className="badge badge-neutral">{selected.otherCount} pending/failed</span>
          )}
        </div>
      </div>

      <div className="bar-chart-grid" role="img" aria-label="Monthly recorded payment volume chart">
        {monthlyData.map((entry) => {
          const heightPct =
            entry.successfulTotal > 0
              ? Math.max(10, Math.round((entry.successfulTotal / maxAmount) * 100))
              : 4;
          const isSelected = selected.monthKey === entry.monthKey;

          return (
            <button
              key={entry.monthKey}
              type="button"
              className={`bar-col-btn ${isSelected ? "bar-col-btn-active" : ""}`}
              onMouseEnter={() => setHoveredMonth(entry.monthKey)}
              onFocus={() => setHoveredMonth(entry.monthKey)}
              onClick={() => setHoveredMonth(entry.monthKey)}
              title={`${entry.label}: ${formatINR(entry.successfulTotal)}`}
            >
              <div className="bar-col-track">
                <div
                  className={`bar-col-fill ${
                    entry.successfulTotal === 0 ? "bar-col-fill-muted" : ""
                  }`}
                  style={{ height: `${heightPct}%` }}
                />
              </div>
              <span className="bar-col-label">{entry.label}</span>
            </button>
          );
        })}
      </div>
    </div>
  );
}
