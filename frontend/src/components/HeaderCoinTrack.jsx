import React from "react";

/**
 * Single 3D metallic gold ₹ coin with subtle AutoPay purple enamel rim accents.
 * Travels horizontally INSIDE the white rounded navbar container:
 * Logo side (left) -> BEHIND the Overview / Autopays / Transactions pill -> Profile side (right).
 *
 * Clipped strictly to the navbar pill bounds via an inset overflow-hidden layer
 * (so dropdown popovers on the navbar shell remain unclipped).
 * Uses pure CSS keyframes, 3D transforms (perspective + rotateY), and container-query
 * width (cqw) with zero JS timers or layout shift.
 */
export default function HeaderCoinTrack() {
  return (
    <div className="header-coin-track" aria-hidden="true">
      {/* Subtle whisper-thin sheen rail running horizontally inside the navbar */}
      <span className="header-coin-rail" />

      {/* Horizontal travel carrier */}
      <div className="header-coin-runner">
        {/* Soft dynamic shadow beneath the coin inside the navbar */}
        <span className="header-coin-shadow" />

        {/* Gentle vertical bounce + 3D perspective stage */}
        <div className="header-coin-bounce">
          {/* 3D flipping & rolling metallic coin */}
          <div className="header-coin-3d">
            {/* Inner rim depth slices for rich metallic edge thickness during flips */}
            <span className="header-coin-edge header-coin-edge-1" />
            <span className="header-coin-edge header-coin-edge-mid" />
            <span className="header-coin-edge header-coin-edge-2" />

            {/* Front face */}
            <div className="header-coin-face header-coin-front">
              <span className="header-coin-ring" />
              <span className="header-coin-symbol">₹</span>
              <span className="header-coin-gloss" />
            </div>

            {/* Back face */}
            <div className="header-coin-face header-coin-back">
              <span className="header-coin-ring" />
              <span className="header-coin-symbol">₹</span>
              <span className="header-coin-gloss" />
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}
