import React from "react";

/**
 * Vector APM monogram logo with modern dark-slate & teal fintech styling.
 */
export default function BrandLogo({ size = 40 }) {
  return (
    <svg
      width={size}
      height={size}
      viewBox="0 0 128 128"
      fill="none"
      xmlns="http://www.w3.org/2000/svg"
      aria-label="Autopay Manager APM Logo"
      style={{ flexShrink: 0, display: "block" }}
    >
      <rect
        x="8"
        y="8"
        width="112"
        height="112"
        rx="28"
        fill="#0F172A"
        stroke="#0F766E"
        strokeWidth="6"
      />
      <path
        d="M42 74 C46 53, 57 44, 67 44 C76 44, 80 51, 79 59 C78 67, 68 72, 54 73 Z"
        fill="#14B8A6"
        fillOpacity="0.28"
      />
      <path
        d="M27 84 L48 45 C52 38, 60 35, 67 35 C76 35, 81 42, 80 52 C79 62, 70 68, 56 69 L39 70"
        stroke="#F8FAFC"
        strokeWidth="10"
        strokeLinecap="round"
        strokeLinejoin="round"
      />
      <path d="M51 58 L51 84" stroke="#F8FAFC" strokeWidth="10" strokeLinecap="round" />
      <path d="M67 57 L67 84" stroke="#14B8A6" strokeWidth="10" strokeLinecap="round" />
      <path
        d="M84 84 L84 48 L96 68 L108 42 L108 84"
        stroke="#F8FAFC"
        strokeWidth="10"
        strokeLinecap="round"
        strokeLinejoin="round"
      />
    </svg>
  );
}
