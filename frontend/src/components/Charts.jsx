import React from "react";
import { formatCycleLabel, formatINR } from "../utils/formatters";

const PALETTE = [
  "#7651c9",
  "#33205e",
  "#21865a",
  "#d99035",
  "#dc5555",
  "#5e7ce2",
  "#8e6bd6",
  "#1e9e89",
];

/**
 * Responsive SVG bar chart showing monthly spending trend from real SUCCESSFUL transactions.
 */
export function SpendingTrendChart({ data = [] }) {
  if (!data || data.length === 0 || data.every((d) => Number(d.amount) === 0)) {
    return (
      <div className="empty-state" style={{ padding: "1.6rem 0.75rem", fontSize: "0.86rem" }}>
        No successful transactions logged in the last 6 months yet.
      </div>
    );
  }

  const maxVal = Math.max(...data.map((d) => Number(d.amount || 0)), 1);
  const barWidth = 44;
  const gap = 28;
  const chartHeight = 150;
  const topPad = 24;
  const bottomPad = 30;
  const width = data.length * (barWidth + gap) + gap;

  return (
    <div style={{ width: "100%", overflowX: "auto" }}>
      <svg
        viewBox={`0 0 ${width} ${chartHeight + topPad + bottomPad}`}
        style={{ width: "100%", maxHeight: "230px", display: "block" }}
        role="img"
        aria-label="Monthly spending trend bar chart"
      >
        <defs>
          <linearGradient id="trendGrad" x1="0" y1="0" x2="0" y2="1">
            <stop offset="0%" stopColor="#7651c9" />
            <stop offset="100%" stopColor="#33205e" />
          </linearGradient>
        </defs>
        {[0, 0.5, 1].map((t) => {
          const y = topPad + chartHeight * (1 - t);
          return (
            <line
              key={t}
              x1={gap / 2}
              y1={y}
              x2={width - gap / 2}
              y2={y}
              stroke="#e8e2f2"
              strokeDasharray={t === 0 ? "0" : "4 4"}
            />
          );
        })}
        {data.map((point, idx) => {
          const val = Number(point.amount || 0);
          const h = Math.max(val > 0 ? 6 : 2, (val / maxVal) * chartHeight);
          const x = gap + idx * (barWidth + gap);
          const y = topPad + chartHeight - h;
          return (
            <g key={point.label}>
              <rect
                x={x}
                y={y}
                width={barWidth}
                height={h}
                rx={8}
                fill="url(#trendGrad)"
                opacity={val > 0 ? 1 : 0.25}
              >
                <title>
                  {point.label}: {formatINR(val)} ({point.count} txn)
                </title>
              </rect>
              {val > 0 && (
                <text
                  x={x + barWidth / 2}
                  y={y - 6}
                  textAnchor="middle"
                  fontSize="10"
                  fontWeight="700"
                  fill="#33205e"
                >
                  ₹{Math.round(val).toLocaleString("en-IN")}
                </text>
              )}
              <text
                x={x + barWidth / 2}
                y={topPad + chartHeight + 18}
                textAnchor="middle"
                fontSize="11"
                fill="#655c75"
              >
                {point.label}
              </text>
            </g>
          );
        })}
      </svg>
    </div>
  );
}

/**
 * Horizontal proportional bars for category-wise monthly recurring expenditure.
 */
export function CategoryBarChart({ data = [] }) {
  if (!data || data.length === 0) {
    return (
      <div className="empty-state" style={{ padding: "1.6rem 0.75rem", fontSize: "0.86rem" }}>
        No active subscriptions yet.
      </div>
    );
  }
  const total = data.reduce((sum, item) => sum + Number(item.monthlyAmount || 0), 0);
  return (
    <div>
      {data.map((item, idx) => {
        const val = Number(item.monthlyAmount || 0);
        const pct = total > 0 ? Math.min(100, Math.round((val / total) * 100)) : 0;
        return (
          <div className="bar-row" key={item.category}>
            <div className="bar-label-line">
              <span>
                {item.category} ({item.count})
              </span>
              <span className="num">
                {formatINR(val)}/mo • {pct}%
              </span>
            </div>
            <div className="bar-track">
              <div
                className="bar-fill"
                style={{
                  width: `${pct}%`,
                  background: PALETTE[idx % PALETTE.length],
                }}
              />
            </div>
          </div>
        );
      })}
    </div>
  );
}

/**
 * SVG donut chart showing Active / Paused / Cancelled subscription distribution.
 */
export function StatusDonutChart({ data = [] }) {
  const colors = {
    ACTIVE: "#21865a",
    PAUSED: "#d99035",
    CANCELLED: "#dc5555",
  };
  const total = data.reduce((sum, s) => sum + Number(s.count || 0), 0);
  if (total === 0) {
    return (
      <div className="empty-state" style={{ padding: "1.6rem 0.75rem", fontSize: "0.86rem" }}>
        No subscriptions to display yet.
      </div>
    );
  }

  const radius = 58;
  const circumference = 2 * Math.PI * radius;
  let offset = 0;

  return (
    <div style={{ display: "flex", alignItems: "center", gap: "1.5rem", flexWrap: "wrap", justifyContent: "center" }}>
      <svg width="160" height="160" viewBox="0 0 160 160" role="img" aria-label="Subscription status distribution">
        <circle cx="80" cy="80" r={radius} fill="none" stroke="#e8e2f2" strokeWidth="22" />
        {data.map((slice) => {
          const val = Number(slice.count || 0);
          if (val <= 0) return null;
          const dash = (val / total) * circumference;
          const seg = (
            <circle
              key={slice.status}
              cx="80"
              cy="80"
              r={radius}
              fill="none"
              stroke={colors[slice.status] || "#7651c9"}
              strokeWidth="22"
              strokeDasharray={`${dash} ${circumference - dash}`}
              strokeDashoffset={-offset}
              transform="rotate(-90 80 80)"
            >
              <title>
                {slice.status}: {val}
              </title>
            </circle>
          );
          offset += dash;
          return seg;
        })}
        <text x="80" y="75" textAnchor="middle" fontSize="24" fontWeight="800" fill="#33205e">
          {total}
        </text>
        <text x="80" y="95" textAnchor="middle" fontSize="11" fill="#655c75">
          Total
        </text>
      </svg>

      <div style={{ display: "flex", flexDirection: "column", gap: "0.55rem", minWidth: "130px" }}>
        {data.map((slice) => {
          const pct = Math.round((Number(slice.count || 0) / total) * 100);
          return (
            <div key={slice.status} style={{ display: "flex", alignItems: "center", justifyContent: "space-between", gap: "0.75rem" }}>
              <span style={{ display: "inline-flex", alignItems: "center", gap: "0.45rem", fontSize: "0.86rem" }}>
                <span
                  style={{
                    width: "10px",
                    height: "10px",
                    borderRadius: "50%",
                    background: colors[slice.status] || "#7651c9",
                    display: "inline-block",
                  }}
                />
                {slice.status}
              </span>
              <strong className="num" style={{ fontSize: "0.86rem" }}>
                {slice.count} ({pct}%)
              </strong>
            </div>
          );
        })}
      </div>
    </div>
  );
}

/**
 * Paired comparison bars for Monthly Equivalent vs Yearly Projected expenditure by billing cycle.
 */
export function MonthlyVsYearlyChart({ data = [] }) {
  if (!data || data.length === 0) {
    return (
      <div className="empty-state" style={{ padding: "1.6rem 0.75rem", fontSize: "0.86rem" }}>
        Add active subscriptions to compare monthly vs yearly spend.
      </div>
    );
  }
  const maxYearly = Math.max(...data.map((d) => Number(d.yearlyProjected || 0)), 1);

  return (
    <div style={{ display: "flex", flexDirection: "column", gap: "0.9rem" }}>
      <div style={{ display: "flex", gap: "1rem", fontSize: "0.78rem", color: "var(--text-secondary)" }}>
        <span style={{ display: "inline-flex", alignItems: "center", gap: "0.35rem" }}>
          <span style={{ width: "10px", height: "10px", borderRadius: "3px", background: "#7651c9" }} />
          Monthly eq.
        </span>
        <span style={{ display: "inline-flex", alignItems: "center", gap: "0.35rem" }}>
          <span style={{ width: "10px", height: "10px", borderRadius: "3px", background: "#33205e" }} />
          Yearly projected
        </span>
      </div>
      {data.map((row) => {
        const mPct = Math.max(2, Math.round((Number(row.monthlyEquivalent || 0) / maxYearly) * 100));
        const yPct = Math.max(2, Math.round((Number(row.yearlyProjected || 0) / maxYearly) * 100));
        return (
          <div key={row.cycle}>
            <div className="bar-label-line">
              <span>
                {formatCycleLabel(row.cycle)} ({row.count})
              </span>
              <span className="num">
                {formatINR(row.monthlyEquivalent)}/mo · {formatINR(row.yearlyProjected)}/yr
              </span>
            </div>
            <div className="bar-track" style={{ marginBottom: "4px" }}>
              <div className="bar-fill" style={{ width: `${mPct}%`, background: "#7651c9" }} />
            </div>
            <div className="bar-track">
              <div className="bar-fill" style={{ width: `${yPct}%`, background: "#33205e" }} />
            </div>
          </div>
        );
      })}
    </div>
  );
}
