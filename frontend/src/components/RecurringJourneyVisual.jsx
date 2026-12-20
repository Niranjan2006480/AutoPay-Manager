import React, { useEffect, useState } from "react";
import {
  ArrowRight,
  BellRing,
  CalendarClock,
  CheckCircle2,
  CreditCard,
  Landmark,
  PauseCircle,
  PlusCircle,
  ReceiptIndianRupee,
  SlidersHorizontal,
  Smartphone,
} from "lucide-react";
import BrandLogo from "./BrandLogo";

const JOURNEY_STEPS = [
  {
    id: "create",
    step: "01",
    label: "Create Mandate",
    detail: "Set cycle & funding source",
    icon: PlusCircle,
  },
  {
    id: "reminders",
    step: "02",
    label: "Reminders",
    detail: "T-7d · T-1d · Due day",
    icon: BellRing,
  },
  {
    id: "track",
    step: "03",
    label: "Track Payments",
    detail: "Every debit logged cleanly",
    icon: ReceiptIndianRupee,
  },
  {
    id: "manage",
    step: "04",
    label: "Manage Mandates",
    detail: "Pause, resume or update",
    icon: SlidersHorizontal,
  },
];

/**
 * Abstract animated fintech illustration depicting the AutoPay Manager recurring payment flow.
 * Strictly avoids fictional currency amounts, merchant names, or mock transaction data.
 */
export default function RecurringJourneyVisual({ variant = "login" }) {
  const [activeIndex, setActiveIndex] = useState(0);
  const [paused, setPaused] = useState(false);

  useEffect(() => {
    if (paused) return;
    const prefersReduced =
      typeof window !== "undefined" &&
      window.matchMedia &&
      window.matchMedia("(prefers-reduced-motion: reduce)").matches;
    if (prefersReduced) return;

    const timer = setInterval(() => {
      setActiveIndex((prev) => (prev + 1) % JOURNEY_STEPS.length);
    }, 2600);
    return () => clearInterval(timer);
  }, [paused]);

  if (variant === "hero") {
    return (
      <div
        className="hero-visual-stage"
        aria-label="Animated overview of recurring mandate automation"
        onMouseEnter={() => setPaused(true)}
        onMouseLeave={() => setPaused(false)}
      >
        {/* Ambient drifting lavender aura */}
        <div className="hero-aura hero-aura-one" aria-hidden="true" />
        <div className="hero-aura hero-aura-two" aria-hidden="true" />

        {/* Subtle SVG orbit rings & flow paths */}
        <svg
          className="hero-orbit-svg"
          viewBox="0 0 520 440"
          fill="none"
          xmlns="http://www.w3.org/2000/svg"
          aria-hidden="true"
        >
          <circle
            cx="260"
            cy="220"
            r="168"
            className="hero-orbit-ring"
            strokeDasharray="6 10"
          />
          <circle
            cx="260"
            cy="220"
            r="120"
            className="hero-orbit-ring hero-orbit-ring-inner"
          />
          <path
            d="M115 110 C175 145, 200 175, 260 220"
            className="hero-flow-line"
          />
          <path
            d="M405 118 C345 150, 320 178, 260 220"
            className="hero-flow-line hero-flow-line-delay"
          />
          <path
            d="M122 332 C180 296, 205 268, 260 220"
            className="hero-flow-line hero-flow-line-delay-2"
          />
          <path
            d="M398 326 C340 292, 315 265, 260 220"
            className="hero-flow-line hero-flow-line-delay-3"
          />
        </svg>

        {/* Central Hub Card */}
        <div className="hero-hub-card">
          <div className="hero-hub-glow" aria-hidden="true" />
          <BrandLogo variant="emblem" size={46} surface="dark" />
          <div className="hero-hub-title">Recurring Hub</div>
          <div className="hero-hub-cycles">
            <span>Weekly</span>
            <span>Monthly</span>
            <span>Quarterly</span>
            <span>Yearly</span>
          </div>
          <div className="hero-hub-status">
            <span className="hero-live-dot" aria-hidden="true" />
            <span>{JOURNEY_STEPS[activeIndex].label}</span>
          </div>
        </div>

        {/* Floating Card 1: Calendar Schedule */}
        <div
          className={`hero-float-card hero-float-tl ${activeIndex === 0 ? "is-highlighted" : ""}`}
        >
          <div className="hero-float-icon">
            <CalendarClock size={18} />
          </div>
          <div>
            <div className="hero-float-title">Billing Schedule</div>
            <div className="hero-float-dots" aria-hidden="true">
              <span className="hero-cal-dot" />
              <span className="hero-cal-dot is-active" />
              <span className="hero-cal-dot" />
              <span className="hero-cal-dot is-active" />
            </div>
          </div>
        </div>

        {/* Floating Card 2: Smart Reminders */}
        <div
          className={`hero-float-card hero-float-tr ${activeIndex === 1 ? "is-highlighted" : ""}`}
        >
          <div className="hero-float-icon hero-float-icon-bell">
            <BellRing size={18} />
          </div>
          <div>
            <div className="hero-float-title">Pre-Debit Alerts</div>
            <div className="hero-float-meta">T-7d · T-1d · 9:00 AM IST</div>
          </div>
        </div>

        {/* Floating Card 3: Payment Channels (Abstract Icons Only) */}
        <div
          className={`hero-float-card hero-float-bl ${activeIndex === 2 ? "is-highlighted" : ""}`}
        >
          <div className="hero-float-title">Funding Channels</div>
          <div className="hero-channel-pills">
            <span className="hero-mini-pill">
              <Smartphone size={12} /> UPI
            </span>
            <span className="hero-mini-pill">
              <CreditCard size={12} /> Card
            </span>
            <span className="hero-mini-pill">
              <Landmark size={12} /> Bank
            </span>
          </div>
        </div>

        {/* Floating Card 4: Lifecycle Control */}
        <div
          className={`hero-float-card hero-float-br ${activeIndex === 3 ? "is-highlighted" : ""}`}
        >
          <div className="hero-float-title">Mandate Control</div>
          <div className="hero-lifecycle-row">
            <span className="hero-state-pill is-active-state">
              <CheckCircle2 size={12} /> Active
            </span>
            <span className="hero-state-pill">
              <PauseCircle size={12} /> Pause
            </span>
          </div>
        </div>
      </div>
    );
  }

  // Login Left-Section Variant: Compact, atmospheric animated recurring-payment journey
  return (
    <div
      className="login-journey-wrap"
      aria-label="Animated recurring payment journey: Create Mandate, Reminders, Track Payments, Manage Mandates"
      onMouseEnter={() => setPaused(true)}
      onMouseLeave={() => setPaused(false)}
    >
      {/* Floating Abstract Payment Cards */}
      <div className="login-visual-scene" aria-hidden="true">
        <div className="login-float-card login-float-card-a">
          <div className="login-card-chip" />
          <div className="login-card-lines">
            <span className="login-skeleton-bar w-65" />
            <span className="login-skeleton-bar w-40" />
          </div>
          <div className="login-card-icon-badge">
            <Smartphone size={15} />
            <span>UPI Mandate</span>
          </div>
        </div>

        <div className="login-float-card login-float-card-b">
          <div className="login-mini-icon-circle login-bell-anim">
            <BellRing size={16} />
          </div>
          <div className="login-float-card-copy">
            <span className="login-float-label">Smart Reminder</span>
            <span className="login-float-sub">9:00 AM IST Alert</span>
          </div>
        </div>

        <div className="login-float-card login-float-card-c">
          <div className="login-mini-icon-circle login-cal-anim">
            <CalendarClock size={16} />
          </div>
          <div className="login-float-card-copy">
            <span className="login-float-label">Auto-Cycle</span>
            <span className="login-float-sub">Weekly · Monthly · Yearly</span>
          </div>
        </div>

        <div className="login-float-card login-float-card-d">
          <div className="login-card-icon-badge">
            <CreditCard size={14} />
            <span>Card &amp; Bank</span>
          </div>
          <div className="login-card-pulse-bars">
            <span />
            <span />
            <span />
            <span />
          </div>
        </div>
      </div>

      {/* Animated 4-Step Payment Journey */}
      <div className="login-journey-panel">
        <div className="login-journey-header">
          <span className="login-journey-kicker">Recurring Payment Journey</span>
          <span className="login-journey-cycle-tag">
            <span className="hero-live-dot" aria-hidden="true" />
            Live flow
          </span>
        </div>

        <div className="login-journey-steps" role="group" aria-label="Payment journey steps">
          {JOURNEY_STEPS.map((step, idx) => {
            const Icon = step.icon;
            const isActive = idx === activeIndex;
            const isCompleted = idx < activeIndex;
            return (
              <React.Fragment key={step.id}>
                <button
                  type="button"
                  className={`login-journey-step ${isActive ? "is-active" : ""} ${
                    isCompleted ? "is-completed" : ""
                  }`}
                  onClick={() => setActiveIndex(idx)}
                  aria-current={isActive ? "step" : undefined}
                >
                  <span className="login-step-icon">
                    <Icon size={15} strokeWidth={2.2} />
                  </span>
                  <span className="login-step-label">{step.label}</span>
                </button>
                {idx < JOURNEY_STEPS.length - 1 && (
                  <span
                    className={`login-step-arrow ${
                      idx < activeIndex ? "is-lit" : ""
                    }`}
                    aria-hidden="true"
                  >
                    <ArrowRight size={13} />
                  </span>
                )}
              </React.Fragment>
            );
          })}
        </div>

        <div className="login-journey-progress" aria-hidden="true">
          <div
            className="login-journey-progress-fill"
            style={{
              width: `${((activeIndex + 1) / JOURNEY_STEPS.length) * 100}%`,
            }}
          />
        </div>

        <div className="login-journey-caption">
          <span className="login-journey-step-num">
            {JOURNEY_STEPS[activeIndex].step}
          </span>
          <span>
            <strong>{JOURNEY_STEPS[activeIndex].label}:</strong>{" "}
            {JOURNEY_STEPS[activeIndex].detail}
          </span>
        </div>
      </div>
    </div>
  );
}
