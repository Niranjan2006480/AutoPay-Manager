import React from "react";

/**
 * Lightweight, pure SVG + CSS keyframes illustration depicting the AutoPay-Manager
 * recurring payment cycle:
 * 1. Calendar date highlights
 * 2. Payment token travels along the curved path through the central wallet hub
 * 3. Subscription card receives a subtle highlight
 * 4. Payment-success green checkmark appears
 * 5. Reminder notification pulses gently
 * 6. Smoothly resets into a continuous seamless cycle
 *
 * Strictly uses real backend counts for the optional contextual status caption —
 * never fabricates amounts, merchants, or dates. Static under prefers-reduced-motion.
 */
export default function RecurringCycleHero({ analytics }) {
  const overdue = Number(analytics?.overdueSubscriptionsCount || 0);
  const expiringTrials = Number(analytics?.expiringTrialsCount || 0);
  const pendingReminders = Number(analytics?.pendingRemindersCount || 0);
  const upcomingCount = Array.isArray(analytics?.upcomingPayments)
    ? analytics.upcomingPayments.length
    : 0;
  const activeCount = Number(analytics?.activeSubscriptions || 0);

  let statusText = "Add a subscription to start automated monitoring.";
  if (overdue > 0) {
    statusText = `${overdue} overdue payment${overdue === 1 ? "" : "s"} need attention.`;
  } else if (expiringTrials > 0) {
    statusText = `${expiringTrials} free trial${expiringTrials === 1 ? "" : "s"} ending soon.`;
  } else if (pendingReminders > 0) {
    statusText = "You have upcoming subscription reminders.";
  } else if (upcomingCount > 0) {
    statusText = "Your next renewal is approaching.";
  } else if (activeCount > 0) {
    statusText = "All recurring payments are being monitored.";
  }

  return (
    <div
      className="cycle-hero-card"
      role="img"
      aria-label={`Animated recurring payment cycle diagram. ${statusText}`}
    >
      <svg
        className="cycle-hero-svg"
        viewBox="0 0 360 198"
        fill="none"
        xmlns="http://www.w3.org/2000/svg"
      >
        <defs>
          <radialGradient id="cycleHubGlow" cx="50%" cy="50%" r="50%">
            <stop offset="0%" stopColor="#7651c9" stopOpacity="0.22" />
            <stop offset="100%" stopColor="#dcd2f5" stopOpacity="0" />
          </radialGradient>
          <linearGradient id="cycleHubFill" x1="0%" y1="0%" x2="100%" y2="100%">
            <stop offset="0%" stopColor="#4a3185" />
            <stop offset="100%" stopColor="#33205e" />
          </linearGradient>
          <linearGradient id="cyclePathGrad" x1="0%" y1="0%" x2="100%" y2="0%">
            <stop offset="0%" stopColor="#dcd2f5" />
            <stop offset="50%" stopColor="#7651c9" />
            <stop offset="100%" stopColor="#dcd2f5" />
          </linearGradient>
          <filter id="cycleSoftShadow" x="-15%" y="-15%" width="130%" height="140%">
            <feDropShadow dx="0" dy="4" stdDeviation="6" floodColor="#33205e" floodOpacity="0.09" />
          </filter>
        </defs>

        {/* Soft ambient halo behind central wallet hub */}
        <circle cx="180" cy="96" r="76" fill="url(#cycleHubGlow)" />
        <ellipse
          cx="180"
          cy="96"
          rx="116"
          ry="66"
          stroke="#dcd2f5"
          strokeWidth="1.2"
          strokeDasharray="4 6"
          opacity="0.7"
        />

        {/* Connected curved payment-flow path */}
        <path
          id="cycleMainPath"
          d="M 88 78 C 122 46, 148 48, 180 78 C 212 108, 236 130, 274 114"
          stroke="url(#cyclePathGrad)"
          strokeWidth="2.5"
          strokeLinecap="round"
          fill="none"
        />
        <path
          d="M 274 114 C 288 106, 286 72, 274 60"
          stroke="#dcd2f5"
          strokeWidth="1.8"
          strokeDasharray="3 4"
          strokeLinecap="round"
          fill="none"
        />
        <path
          d="M 274 60 C 232 22, 128 22, 88 60"
          stroke="#e8e2f2"
          strokeWidth="1.4"
          strokeDasharray="4 6"
          strokeLinecap="round"
          fill="none"
        />

        {/* Travelling payment indicator token (follows curved path smoothly) */}
        <g className="cycle-travel-token">
          <circle r="8" fill="#7651c9" opacity="0.22" />
          <circle r="4.5" fill="#7651c9" />
          <circle r="2" fill="#ffffff" />
          <animateMotion
            dur="7.2s"
            repeatCount="indefinite"
            keyTimes="0;0.14;0.54;0.66;1"
            keyPoints="0;0;1;1;1"
            calcMode="spline"
            keySplines="0 0 1 1;0.4 0 0.2 1;0 0 1 1;0 0 1 1"
            path="M 88 78 C 122 46, 148 48, 180 78 C 212 108, 236 130, 274 114"
          />
        </g>

        {/* STEP 1: Calendar Node (Left) */}
        <g transform="translate(22, 60)" filter="url(#cycleSoftShadow)">
          <rect width="68" height="66" rx="12" fill="#ffffff" stroke="#e8e2f2" strokeWidth="1.2" />
          <rect width="68" height="18" rx="12" fill="#ede7fa" />
          <rect y="12" width="68" height="6" fill="#ede7fa" />
          <circle cx="20" cy="4" r="2.2" fill="#7651c9" />
          <circle cx="48" cy="4" r="2.2" fill="#7651c9" />
          {/* Calendar date grid */}
          <rect x="11" y="26" width="11" height="9" rx="2.5" fill="#f2effb" />
          <rect x="28" y="26" width="11" height="9" rx="2.5" fill="#f2effb" />
          <rect x="45" y="26" width="11" height="9" rx="2.5" fill="#f2effb" />
          <rect x="11" y="40" width="11" height="9" rx="2.5" fill="#f2effb" />
          <rect
            className="cycle-cal-highlight"
            x="28"
            y="40"
            width="11"
            height="9"
            rx="2.5"
            fill="#7651c9"
          />
          <rect x="45" y="40" width="11" height="9" rx="2.5" fill="#f2effb" />
          <text
            x="34"
            y="59.5"
            textAnchor="middle"
            fontSize="7"
            fontWeight="700"
            fill="#655c75"
            letterSpacing="0.04em"
          >
            CYCLE
          </text>
        </g>

        {/* CENTRAL HUB: Floating Wallet / Payment Hub */}
        <g className="cycle-wallet-float">
          <g transform="translate(144, 62)" filter="url(#cycleSoftShadow)">
            <rect width="72" height="66" rx="18" fill="url(#cycleHubFill)" />
            <rect
              x="1"
              y="1"
              width="70"
              height="64"
              rx="17"
              stroke="#dcd2f5"
              strokeOpacity="0.45"
              strokeWidth="1"
            />
            {/* Minimalist wallet emblem */}
            <rect x="19" y="22" width="34" height="24" rx="5" fill="#ffffff" fillOpacity="0.16" stroke="#ffffff" strokeWidth="1.8" />
            <path d="M 19 29 H 53" stroke="#dcd2f5" strokeWidth="1.4" />
            <rect x="40" y="33" width="14" height="8" rx="3" fill="#7651c9" stroke="#ffffff" strokeWidth="1.2" />
            <circle cx="45" cy="37" r="1.4" fill="#ffffff" />
            {/* Tiny rotating recurring ring accent */}
            <path
              d="M 27 14 A 11 11 0 0 1 45 14"
              stroke="#dcd2f5"
              strokeWidth="1.5"
              strokeLinecap="round"
              fill="none"
            />
          </g>
        </g>

        {/* STEP 3 & 4: Subscription Payment Card + Success Checkmark (Bottom-Right) */}
        <g transform="translate(262, 92)" filter="url(#cycleSoftShadow)">
          <rect
            className="cycle-card-glow"
            width="78"
            height="56"
            rx="12"
            fill="#ffffff"
            stroke="#e8e2f2"
            strokeWidth="1.4"
          />
          <rect x="10" y="12" width="22" height="14" rx="3.5" fill="#ede7fa" />
          <rect x="14" y="16" width="14" height="2" rx="1" fill="#7651c9" opacity="0.65" />
          <rect x="10" y="34" width="36" height="4" rx="2" fill="#dcd2f5" />
          <rect x="10" y="42" width="24" height="3.5" rx="1.75" fill="#f2effb" />

          {/* Payment-success green checkmark badge */}
          <g className="cycle-check-badge" transform="translate(56, 10)">
            <circle cx="9" cy="9" r="9.5" fill="#21865a" />
            <path
              d="M 5.2 9.2 L 7.8 11.8 L 13 6.5"
              stroke="#ffffff"
              strokeWidth="2"
              strokeLinecap="round"
              strokeLinejoin="round"
              fill="none"
            />
          </g>
        </g>

        {/* STEP 5: Reminder Notification Bell (Top-Right) */}
        <g transform="translate(266, 26)" filter="url(#cycleSoftShadow)">
          <circle className="cycle-bell-pulse-ring" cx="22" cy="22" r="21" fill="#7651c9" opacity="0" />
          <rect width="44" height="44" rx="13" fill="#ffffff" stroke="#e8e2f2" strokeWidth="1.2" />
          <g className="cycle-bell-icon" transform="translate(12, 12)">
            <path
              d="M 10 2.5 C 6.9 2.5 4.8 4.8 4.8 8 V 11.8 L 3.3 13.8 C 2.9 14.3 3.3 15 3.9 15 H 16.1 C 16.7 15 17.1 14.3 16.7 13.8 L 15.2 11.8 V 8 C 15.2 4.8 13.1 2.5 10 2.5 Z"
              fill="#ede7fa"
              stroke="#7651c9"
              strokeWidth="1.5"
              strokeLinejoin="round"
            />
            <path d="M 8.2 15.5 C 8.5 16.7 9.2 17.3 10 17.3 C 10.8 17.3 11.5 16.7 11.8 15.5" stroke="#7651c9" strokeWidth="1.5" strokeLinecap="round" fill="none" />
          </g>
          <circle cx="33" cy="11" r="3.8" fill="#7651c9" stroke="#ffffff" strokeWidth="1.5" />
        </g>

        {/* Subtle bottom milestone labels */}
        <text x="56" y="144" textAnchor="middle" fontSize="8" fontWeight="600" fill="#655c75">
          Due Date
        </text>
        <text x="180" y="146" textAnchor="middle" fontSize="8" fontWeight="600" fill="#33205e">
          AutoPay Hub
        </text>
        <text x="301" y="162" textAnchor="middle" fontSize="8" fontWeight="600" fill="#655c75">
          Confirmed
        </text>
      </svg>

      <div className="cycle-hero-caption">
        <span className="cycle-caption-dot" aria-hidden="true" />
        <span>{statusText}</span>
      </div>
    </div>
  );
}
