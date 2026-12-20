import React from "react";

/**
<<<<<<< HEAD
 * Official AutoPay Manager brand mark rendered from the provided high-resolution PNG assets.
 * - variant="full": complete logo lockup (emblem + AutoPay Manager wordmark) for spacious areas.
 * - variant="emblem": compact emblem-only icon for tight spaces, mobile navbars, and hubs.
 * - surface="dark": wraps the mark in a crisp white pill/tile to preserve contrast on Royal Purple backgrounds.
=======
 * Vector APM monogram logo with modern dark-slate & teal fintech styling.
>>>>>>> 32c9b694860aa3acaa5af55e240ea7cdcc8fe806
 */
export default function BrandLogo({
  variant = "emblem",
  size = 40,
  surface = "light",
  responsive = false,
  className = "",
}) {
  const isFull = variant === "full";
  const surfaceClass = surface === "dark" ? "brand-logo-on-dark" : "";

  if (responsive) {
    return (
      <span
        className={`brand-logo-frame brand-logo-responsive ${surfaceClass} ${className}`.trim()}
      >
        <img
          src="/brand/autopay-logo-full.png"
          alt="Autopay Manager"
          className="brand-logo-img brand-logo-full brand-show-desktop"
          style={{ height: `${size}px` }}
          draggable="false"
        />
        <img
          src="/brand/autopay-emblem.png"
          alt="Autopay Manager"
          className="brand-logo-img brand-logo-emblem brand-show-mobile"
          style={{ width: `${size}px`, height: `${size}px` }}
          draggable="false"
        />
      </span>
    );
  }

  const src = isFull ? "/brand/autopay-logo-full.png" : "/brand/autopay-emblem.png";
  const imgClass = isFull ? "brand-logo-full" : "brand-logo-emblem";
  const imgStyle = isFull
    ? { height: `${size}px` }
    : { width: `${size}px`, height: `${size}px` };

  if (surface === "dark") {
    return (
      <span className={`brand-logo-frame brand-logo-on-dark ${className}`.trim()}>
        <img
          src={src}
          alt="Autopay Manager"
          className={`brand-logo-img ${imgClass}`}
          style={imgStyle}
          draggable="false"
        />
      </span>
    );
  }

  return (
<<<<<<< HEAD
    <img
      src={src}
      alt="Autopay Manager"
      className={`brand-logo-img ${imgClass} ${className}`.trim()}
      style={imgStyle}
      draggable="false"
    />
=======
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
>>>>>>> 32c9b694860aa3acaa5af55e240ea7cdcc8fe806
  );
}
