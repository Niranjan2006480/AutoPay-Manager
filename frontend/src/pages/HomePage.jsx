import React, { useEffect, useState } from "react";
import { Link } from "react-router-dom";
import {
  ArrowRight,
  BellRing,
  CalendarClock,
  CreditCard,
  Layers,
  Menu,
  PauseCircle,
  PlusCircle,
  ReceiptIndianRupee,
  RefreshCw,
  ShieldCheck,
  SlidersHorizontal,
  X,
} from "lucide-react";
import BrandLogo from "../components/BrandLogo";
import RecurringJourneyVisual from "../components/RecurringJourneyVisual";

const FEATURES = [
  {
    icon: Layers,
    title: "Unified Mandate Vault",
    description:
      "Bring UPI autopays, credit cards, debit cards, and bank mandates together in one calm, searchable view.",
  },
  {
    icon: RefreshCw,
    title: "Smart Cycle Normalization",
    description:
      "Automatically normalize weekly, monthly, quarterly, and yearly commitments into a clear monthly view.",
  },
  {
    icon: BellRing,
    title: "Automated 9:00 AM IST Alerts",
    description:
      "Stay prepared before debits happen with scheduled reminders 7 days before, 1 day before, and on payment day.",
  },
  {
    icon: ReceiptIndianRupee,
    title: "Complete Payment Ledger",
    description:
      "Log settled, pending, and failed payments with reference IDs and mandate filters for clean reconciliation.",
  },
  {
    icon: PauseCircle,
    title: "Pause & Resume Anytime",
    description:
      "Temporarily suspend mandates without losing history—pending reminders pause automatically alongside them.",
  },
  {
    icon: ShieldCheck,
    title: "Private Personal Workspace",
    description:
      "Every mandate, transaction, and reminder stays strictly tied to your own authenticated account.",
  },
];

const STEPS = [
  {
    num: "01",
    icon: PlusCircle,
    title: "Create Mandate",
    description:
      "Add your recurring commitment, select its billing cycle, choose a payment method, and set the next debit date.",
  },
  {
    num: "02",
    icon: BellRing,
    title: "Get Timely Reminders",
    description:
      "Our daily 9:00 AM IST scheduler prepares 7-day, 1-day, and due-day alerts automatically so nothing surprises you.",
  },
  {
    num: "03",
    icon: ReceiptIndianRupee,
    title: "Track Every Payment",
    description:
      "Record payment references across active mandates and review your complete status history in the ledger.",
  },
  {
    num: "04",
    icon: SlidersHorizontal,
    title: "Manage Effortlessly",
    description:
      "Edit billing terms, pause or resume recurring commitments, or retire cancelled mandates while keeping audit history.",
  },
];

export default function HomePage() {
  const [scrolled, setScrolled] = useState(false);
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);

  useEffect(() => {
    const onScroll = () => setScrolled(window.scrollY > 18);
    onScroll();
    window.addEventListener("scroll", onScroll, { passive: true });
    return () => window.removeEventListener("scroll", onScroll);
  }, []);

  // Scroll-reveal animation for sections (instant fallback if IntersectionObserver unavailable)
  useEffect(() => {
    const elements = Array.from(document.querySelectorAll("[data-reveal]"));
    if (elements.length === 0) return;

    if (
      typeof IntersectionObserver === "undefined" ||
      (window.matchMedia &&
        window.matchMedia("(prefers-reduced-motion: reduce)").matches)
    ) {
      elements.forEach((el) => el.classList.add("is-revealed"));
      return;
    }

    const observer = new IntersectionObserver(
      (entries) => {
        entries.forEach((entry) => {
          if (entry.isIntersecting) {
            entry.target.classList.add("is-revealed");
            observer.unobserve(entry.target);
          }
        });
      },
      { threshold: 0.14, rootMargin: "0px 0px -40px 0px" }
    );

    elements.forEach((el) => observer.observe(el));
    return () => observer.disconnect();
  }, []);

  const handleAnchorClick = (e, id) => {
    e.preventDefault();
    setMobileMenuOpen(false);
    const target = document.getElementById(id);
    if (target) {
      target.scrollIntoView({ behavior: "smooth", block: "start" });
    }
  };

  return (
    <div className="landing-page">
      {/* Ambient Page Aura */}
      <div className="landing-bg-aura landing-bg-aura-1" aria-hidden="true" />
      <div className="landing-bg-aura landing-bg-aura-2" aria-hidden="true" />

      {/* Sticky Floating Public Navbar */}
      <header className="landing-nav-wrap">
        <div className={`landing-nav-shell ${scrolled ? "is-scrolled" : ""}`}>
          <Link to="/" className="nav-brand-link" aria-label="Autopay Manager home">
            <BrandLogo variant="full" responsive size={40} />
          </Link>

          <nav className="landing-nav-links" aria-label="Landing navigation">
            <a
              href="#features"
              className="landing-nav-link"
              onClick={(e) => handleAnchorClick(e, "features")}
            >
              Features
            </a>
            <a
              href="#how-it-works"
              className="landing-nav-link"
              onClick={(e) => handleAnchorClick(e, "how-it-works")}
            >
              How It Works
            </a>
            <a
              href="#get-started"
              className="landing-nav-link"
              onClick={(e) => handleAnchorClick(e, "get-started")}
            >
              Get Started
            </a>
          </nav>

          <div className="landing-nav-actions">
            <Link to="/login" className="btn btn-ghost btn-pill">
              Sign In
            </Link>
            <Link to="/register" className="btn btn-primary btn-pill">
              <span>Register</span>
              <ArrowRight size={15} />
            </Link>
          </div>

          <button
            type="button"
            className="landing-mobile-toggle"
            aria-label={mobileMenuOpen ? "Close menu" : "Open menu"}
            aria-expanded={mobileMenuOpen}
            onClick={() => setMobileMenuOpen((prev) => !prev)}
          >
            {mobileMenuOpen ? <X size={20} /> : <Menu size={20} />}
          </button>
        </div>

        {mobileMenuOpen && (
          <div className="landing-mobile-menu" role="menu">
            <a
              href="#features"
              className="landing-mobile-item"
              onClick={(e) => handleAnchorClick(e, "features")}
            >
              Features
            </a>
            <a
              href="#how-it-works"
              className="landing-mobile-item"
              onClick={(e) => handleAnchorClick(e, "how-it-works")}
            >
              How It Works
            </a>
            <a
              href="#get-started"
              className="landing-mobile-item"
              onClick={(e) => handleAnchorClick(e, "get-started")}
            >
              Get Started
            </a>
            <div className="dropdown-divider" />
            <div className="landing-mobile-cta-row">
              <Link to="/login" className="btn btn-secondary btn-pill">
                Sign In
              </Link>
              <Link to="/register" className="btn btn-primary btn-pill">
                Register
              </Link>
            </div>
          </div>
        )}
      </header>

      <main className="landing-main">
        {/* Hero Section */}
        <section className="landing-hero">
          <div className="landing-hero-copy">
            <div className="landing-eyebrow">
              <span className="hero-live-dot" aria-hidden="true" />
              <span>Recurring Finance, Reimagined</span>
            </div>
            <h1 className="landing-hero-title">
              Every recurring payment, calmly under your control.
            </h1>
            <p className="landing-hero-subtitle">
              Track UPI mandates, cards, and bank auto-debits in one thoughtfully
              designed workspace—with automated 9:00 AM IST reminders, normalized
              monthly views, and effortless pause or resume control.
            </p>
            <div className="landing-hero-actions">
              <Link to="/register" className="btn btn-primary btn-pill landing-cta-lg">
                <span>Get Started Free</span>
                <ArrowRight size={17} />
              </Link>
              <Link to="/login" className="btn btn-secondary btn-pill landing-cta-lg">
                Sign In
              </Link>
            </div>
            <div className="landing-hero-highlights">
              <span className="landing-highlight-chip">
                <CreditCard size={14} /> UPI · Card · Bank
              </span>
              <span className="landing-highlight-chip">
                <CalendarClock size={14} /> Automated Alert Schedule
              </span>
              <span className="landing-highlight-chip">
                <SlidersHorizontal size={14} /> Full Lifecycle Control
              </span>
            </div>
          </div>

          <div className="landing-hero-visual">
            <RecurringJourneyVisual variant="hero" />
          </div>
        </section>

        {/* Features Section */}
        <section id="features" className="landing-section">
          <div className="landing-section-head reveal-item" data-reveal>
            <div className="page-eyebrow">Features</div>
            <h2 className="landing-section-title">
              Built to bring quiet clarity to recurring bills.
            </h2>
            <p className="landing-section-subtitle">
              Everything you need to organize mandates, foresee upcoming debits,
              and stay in charge without clutter or spreadsheets.
            </p>
          </div>

          <div className="landing-features-grid">
            {FEATURES.map((feature, idx) => {
              const Icon = feature.icon;
              return (
                <article
                  key={feature.title}
                  className="landing-feature-card reveal-item"
                  data-reveal
                  style={{ transitionDelay: `${idx * 65}ms` }}
                >
                  <div className="landing-feature-icon">
                    <Icon size={20} strokeWidth={2.1} />
                  </div>
                  <h3 className="landing-feature-title">{feature.title}</h3>
                  <p className="landing-feature-desc">{feature.description}</p>
                </article>
              );
            })}
          </div>
        </section>

        {/* How It Works Section */}
        <section id="how-it-works" className="landing-section">
          <div className="landing-section-head reveal-item" data-reveal>
            <div className="page-eyebrow">How It Works</div>
            <h2 className="landing-section-title">
              Four clear steps from setup to calm control.
            </h2>
            <p className="landing-section-subtitle">
              A structured recurring payment workflow that runs seamlessly in the
              background every single day.
            </p>
          </div>

          <div className="landing-steps-grid">
            <div className="landing-steps-connector" aria-hidden="true" />
            {STEPS.map((step, idx) => {
              const Icon = step.icon;
              return (
                <article
                  key={step.num}
                  className="landing-step-card reveal-item"
                  data-reveal
                  style={{ transitionDelay: `${idx * 85}ms` }}
                >
                  <div className="landing-step-top">
                    <span className="landing-step-num">{step.num}</span>
                    <span className="landing-step-icon-circle">
                      <Icon size={18} strokeWidth={2.1} />
                    </span>
                  </div>
                  <h3 className="landing-feature-title">{step.title}</h3>
                  <p className="landing-feature-desc">{step.description}</p>
                </article>
              );
            })}
          </div>
        </section>

        {/* Editorial Architecture Band (Conceptual, Zero Fake Numbers) */}
        <section className="landing-section landing-concept-band reveal-item" data-reveal>
          <div className="landing-concept-card">
            <div className="page-eyebrow">Cycle Intelligence</div>
            <h3 className="landing-concept-title">
              Mixed billing cycles, normalized automatically.
            </h3>
            <p className="landing-feature-desc">
              Combine weekly, monthly, quarterly, and yearly commitments into a
              single consistent monthly view.
            </p>
            <div className="landing-cycle-flow" aria-hidden="true">
              <span>Weekly</span>
              <span>Monthly</span>
              <span>Quarterly</span>
              <span>Yearly</span>
              <ArrowRight size={15} className="text-accent" />
              <span className="is-primary-pill">Monthly View</span>
            </div>
          </div>

          <div className="landing-concept-card">
            <div className="page-eyebrow">Alert Rhythm</div>
            <h3 className="landing-concept-title">
              Three timely checkpoints before every debit.
            </h3>
            <p className="landing-feature-desc">
              Reminders automatically skip past dates and pause whenever a
              mandate is paused or cancelled.
            </p>
            <div className="landing-cycle-flow" aria-hidden="true">
              <span>7 Days Before</span>
              <ArrowRight size={14} className="text-accent" />
              <span>1 Day Before</span>
              <ArrowRight size={14} className="text-accent" />
              <span className="is-primary-pill">Payment Day</span>
            </div>
          </div>
        </section>

        {/* Get Started CTA Section */}
        <section id="get-started" className="landing-section">
          <div className="landing-cta-banner reveal-item" data-reveal>
            <div className="auth-ambient-orb auth-ambient-orb-1" aria-hidden="true" />
            <div className="auth-ambient-orb auth-ambient-orb-2" aria-hidden="true" />
            <div className="landing-cta-content">
              <div className="landing-cta-eyebrow">Start Organizing Today</div>
              <h2 className="landing-cta-title">
                Ready to take control of your recurring mandates?
              </h2>
              <p className="landing-cta-copy">
                Create your workspace in seconds and bring every active
                subscription, utility, and card auto-debit into one crisp view.
              </p>
              <div className="landing-cta-actions">
                <Link to="/register" className="btn btn-cta-white btn-pill landing-cta-lg">
                  <span>Create Free Account</span>
                  <ArrowRight size={17} />
                </Link>
                <Link to="/login" className="btn btn-cta-ghost btn-pill landing-cta-lg">
                  Sign In
                </Link>
              </div>
            </div>
          </div>
        </section>
      </main>

      {/* Minimal Editorial Footer */}
      <footer className="landing-footer">
        <div className="landing-footer-inner">
          <Link to="/" className="nav-brand-link" aria-label="Autopay Manager home">
            <BrandLogo variant="full" size={38} />
          </Link>
          <div className="landing-footer-links">
            <a href="#features" onClick={(e) => handleAnchorClick(e, "features")}>
              Features
            </a>
            <a href="#how-it-works" onClick={(e) => handleAnchorClick(e, "how-it-works")}>
              How It Works
            </a>
            <Link to="/login">Sign In</Link>
            <Link to="/register">Register</Link>
          </div>
          <div className="landing-footer-copy">
            Personal recurring mandate control
          </div>
        </div>
      </footer>
    </div>
  );
}
