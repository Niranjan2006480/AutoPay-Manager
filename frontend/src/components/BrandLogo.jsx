import React from "react";

/**
 * Official AutoPay Manager brand mark rendered from the provided high-resolution PNG assets.
 * - variant="full": complete logo lockup (emblem + AutoPay Manager wordmark) for spacious areas.
 * - variant="emblem": compact emblem-only icon for tight spaces, mobile navbars, and hubs.
 * - surface="dark": wraps the mark in a crisp white pill/tile to preserve contrast on Royal Purple backgrounds.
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
    <img
      src={src}
      alt="Autopay Manager"
      className={`brand-logo-img ${imgClass} ${className}`.trim()}
      style={imgStyle}
      draggable="false"
    />
  );
}
