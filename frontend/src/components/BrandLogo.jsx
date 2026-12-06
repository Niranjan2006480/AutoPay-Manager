import React from "react";

/**
 * Clean vector version of the APM rounded-square monogram logo (#89B0AE frame,
 * #555B6E APM lettering, and subtle #FFD6BA counter highlight) with transparent background.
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
        x="10"
        y="10"
        width="108"
        height="108"
        rx="28"
        fill="#FAF9F9"
        fillOpacity="0.82"
        stroke="#89B0AE"
        strokeWidth="12"
      />
      <path
        d="M41 72 C46 53, 57 44, 67 44 C76 44, 80 51, 79 59 C78 67, 68 72, 54 73 Z"
        fill="#FFD6BA"
        fillOpacity="0.88"
      />
      <path
        d="M27 84 L48 45 C52 38, 60 35, 67 35 C76 35, 81 42, 80 52 C79 62, 70 68, 56 69 L39 70"
        stroke="#555B6E"
        strokeWidth="10.5"
        strokeLinecap="round"
        strokeLinejoin="round"
      />
      <path d="M51 58 L51 84" stroke="#555B6E" strokeWidth="10.5" strokeLinecap="round" />
      <path d="M67 57 L67 84" stroke="#555B6E" strokeWidth="10.5" strokeLinecap="round" />
      <path
        d="M84 84 L84 48 L96 68 L108 42 L108 84"
        stroke="#555B6E"
        strokeWidth="10.5"
        strokeLinecap="round"
        strokeLinejoin="round"
      />
    </svg>
  );
}
