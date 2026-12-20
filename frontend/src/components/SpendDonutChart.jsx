import React, { useState } from "react";
import { formatINR } from "../utils/formatters";

const CHART_COLORS = ["#0F766E", "#0284C7", "#4F46E5", "#D97706", "#475569"];

/**
 * Lightweight SVG Donut Chart displaying real monthly recurring allocation.
 * Only renders segments derived from active backend mandates.
 */
export default function SpendDonutChart({ items, totalValue, unitLabel = "Monthly Total" }) {
  const [activeIndex, setActiveIndex] = useState(null);

  if (!items || items.length === 0 || totalValue <= 0) {
    return null;
  }

  const size = 168;
  const strokeWidth = 22;
  const radius = (size - strokeWidth) / 2;
  const circumference = 2 * Math.PI * radius;

  let cumulativePercent = 0;
  const segments = items.map((item, idx) => {
    const share = totalValue > 0 ? item.value / totalValue : 0;
    const pct = Math.round(share * 100);
    const dashLength = share * circumference;
    const dashOffset = -cumulativePercent * circumference;
    cumulativePercent += share;

    return {
      ...item,
      color: CHART_COLORS[idx % CHART_COLORS.length],
      pct,
      dashLength,
      dashOffset,
    };
  });

  const focused = activeIndex !== null ? segments[activeIndex] : null;

  return (
    <div className="donut-layout">
      <div className="donut-svg-wrap">
        <svg
          width={size}
          height={size}
          viewBox={`0 0 ${size} ${size}`}
          className="donut-svg"
          role="img"
          aria-label="Recurring spend breakdown chart"
        >
          <circle
            cx={size / 2}
            cy={size / 2}
            r={radius}
            fill="none"
            stroke="#E2E8F0"
            strokeWidth={strokeWidth}
          />
          {segments.map((seg, idx) => {
            const isDimmed = activeIndex !== null && activeIndex !== idx;
            return (
              <circle
                key={seg.key}
                cx={size / 2}
                cy={size / 2}
                r={radius}
                fill="none"
                stroke={seg.color}
                strokeWidth={activeIndex === idx ? strokeWidth + 3 : strokeWidth}
                strokeDasharray={`${seg.dashLength} ${circumference}`}
                strokeDashoffset={seg.dashOffset}
                strokeLinecap="butt"
                transform={`rotate(-90 ${size / 2} ${size / 2})`}
                style={{
                  opacity: isDimmed ? 0.35 : 1,
                  transition: "opacity 0.18s ease, stroke-width 0.18s ease",
                  cursor: "pointer",
                }}
                onMouseEnter={() => setActiveIndex(idx)}
                onMouseLeave={() => setActiveIndex(null)}
              />
            );
          })}
        </svg>

        <div className="donut-center">
          <span className="donut-center-label">{focused ? focused.label : unitLabel}</span>
          <span className="donut-center-value num">
            {formatINR(focused ? focused.value : totalValue)}
          </span>
          {focused && <span className="donut-center-sub num">{focused.pct}% share</span>}
        </div>
      </div>

      <div className="donut-legend">
        {segments.map((seg, idx) => (
          <div
            key={seg.key}
            className={`legend-row ${activeIndex === idx ? "legend-row-active" : ""}`}
            onMouseEnter={() => setActiveIndex(idx)}
            onMouseLeave={() => setActiveIndex(null)}
          >
            <div className="legend-left">
              <span className="legend-dot" style={{ backgroundColor: seg.color }} />
              <span className="legend-label">{seg.label}</span>
              <span className="legend-count">({seg.count})</span>
            </div>
            <div className="legend-right num">
              <span className="legend-amount">{formatINR(seg.value)}</span>
              <span className="legend-pct">{seg.pct}%</span>
            </div>
          </div>
        ))}
      </div>
    </div>
  );
}
