import React, { useState } from "react";
import { Link, useNavigate } from "react-router-dom";
<<<<<<< HEAD
import BrandLogo from "../components/BrandLogo";
import RecurringJourneyVisual from "../components/RecurringJourneyVisual";
import { AlertCircle, ArrowRight } from "lucide-react";
=======
import {
  AlertCircle,
  ArrowRight,
  BellRing,
  CalendarClock,
  Eye,
  EyeOff,
  ShieldCheck,
} from "lucide-react";
>>>>>>> 32c9b694860aa3acaa5af55e240ea7cdcc8fe806
import { api } from "../api/apiClient";
import BrandLogo from "../components/BrandLogo";

export default function LoginPage({ onAuthSuccess, showToast }) {
  const navigate = useNavigate();
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [showPassword, setShowPassword] = useState(false);
  const [error, setError] = useState("");
  const [fieldErrors, setFieldErrors] = useState({});
  const [submitting, setSubmitting] = useState(false);

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError("");
    setFieldErrors({});

    if (!email.trim() || !password) {
      setError("Please enter both email address and password.");
      return;
    }

    setSubmitting(true);
    try {
      const response = await api.login({
        email: email.trim(),
        password,
      });
      onAuthSuccess(response.user);
      showToast(`Welcome back, ${response.user.fullName}!`, "success");
      navigate("/", { replace: true });
    } catch (err) {
      setError(err.message || "Invalid email or password.");
      if (err.validationErrors) {
        setFieldErrors(err.validationErrors);
      }
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="auth-page">
<<<<<<< HEAD
      {/* Left Animated Fintech Journey Showcase */}
      <section className="auth-hero">
        <div className="auth-ambient-orb auth-ambient-orb-1" aria-hidden="true" />
        <div className="auth-ambient-orb auth-ambient-orb-2" aria-hidden="true" />

        <div className="auth-hero-top">
          <Link to="/" className="auth-hero-brand auth-hero-brand-link" aria-label="Autopay Manager home">
            <BrandLogo variant="full" size={42} surface="dark" />
          </Link>
=======
      {/* Left Brand Showcase */}
      <section className="auth-hero">
        <div>
          <div style={{ display: "flex", alignItems: "center", gap: "0.85rem" }}>
            <BrandLogo size={46} />
            <div>
              <div style={{ fontWeight: 700, fontSize: "1.06rem", color: "#F8FAFC" }}>
                Autopay Manager
              </div>
              <div style={{ fontSize: "0.76rem", color: "#5EEAD4", fontWeight: 600 }}>
                Recurring Mandate &amp; Spend Control
              </div>
            </div>
          </div>
>>>>>>> 32c9b694860aa3acaa5af55e240ea7cdcc8fe806

          <h1 className="auth-hero-title">
            Stay ahead of every recurring debit before it leaves your account.
          </h1>
          <p className="auth-hero-copy">
<<<<<<< HEAD
            Centralize UPI mandates, cards, and bank auto-debits in one calm workspace—with
            cycle normalization, smart reminders, and full lifecycle control.
          </p>
        </div>

        <RecurringJourneyVisual variant="login" />
=======
            Centralize UPI mandates, cards, and bank auto-debits in one workspace with normalized
            monthly spending insights, lifecycle controls, and automated reminder alerts.
          </p>

          <div className="auth-feature-list">
            <div className="auth-feature-item">
              <span className="auth-feature-icon">
                <CalendarClock size={18} />
              </span>
              <div>
                <div style={{ fontWeight: 600, marginBottom: "0.15rem" }}>
                  Unified Cycle Normalization
                </div>
                <div style={{ fontSize: "0.81rem", color: "#CBD5E1" }}>
                  Converts weekly, monthly, quarterly, and annual mandates into clear monthly INR totals.
                </div>
              </div>
            </div>

            <div className="auth-feature-item">
              <span className="auth-feature-icon">
                <BellRing size={18} />
              </span>
              <div>
                <div style={{ fontWeight: 600, marginBottom: "0.15rem" }}>
                  Scheduled 9:00 AM IST Alerts
                </div>
                <div style={{ fontSize: "0.81rem", color: "#CBD5E1" }}>
                  Generates 7-day, 1-day, and payment-day reminders automatically for active mandates.
                </div>
              </div>
            </div>

            <div className="auth-feature-item">
              <span className="auth-feature-icon">
                <ShieldCheck size={18} />
              </span>
              <div>
                <div style={{ fontWeight: 600, marginBottom: "0.15rem" }}>
                  Private Account Isolation
                </div>
                <div style={{ fontSize: "0.81rem", color: "#CBD5E1" }}>
                  Protected sign-in sessions keep your recurring mandates and ledger strictly private.
                </div>
              </div>
            </div>
          </div>
        </div>

        <div className="auth-hero-footer">
          <ShieldCheck size={16} color="#5EEAD4" />
          <span>Encrypted credentials and protected session authentication</span>
        </div>
>>>>>>> 32c9b694860aa3acaa5af55e240ea7cdcc8fe806
      </section>

      {/* Right Sign-In Form */}
      <section className="auth-form-side">
        <div className="auth-card">
          <div className="auth-top-brand">
<<<<<<< HEAD
            <BrandLogo variant="full" size={40} />
=======
            <BrandLogo size={38} />
            <div>
              <div style={{ fontWeight: 700, fontSize: "0.96rem", color: "#0F172A" }}>
                Autopay Manager
              </div>
              <div style={{ fontSize: "0.73rem", color: "#64748B", fontWeight: 500 }}>
                Recurring Finance Workspace
              </div>
            </div>
>>>>>>> 32c9b694860aa3acaa5af55e240ea7cdcc8fe806
          </div>

          <h2 className="auth-title">Sign In</h2>
          <p className="auth-subtitle">Access your Autopay Manager workspace.</p>

          {error && (
            <div className="alert-banner alert-error" role="alert">
              <AlertCircle size={18} style={{ flexShrink: 0, marginTop: "1px" }} />
              <span>{error}</span>
            </div>
          )}

          <form onSubmit={handleSubmit} noValidate>
            <div className="form-group">
              <label className="form-label" htmlFor="login-email">
                Email Address
              </label>
              <input
                id="login-email"
                type="email"
                className="form-input"
                placeholder="Enter your email address"
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                autoComplete="email"
                required
              />
              {fieldErrors.email && <span className="field-error">{fieldErrors.email}</span>}
            </div>

            <div className="form-group">
              <label className="form-label" htmlFor="login-password">
                Password
              </label>
              <div className="input-with-toggle">
                <input
                  id="login-password"
                  type={showPassword ? "text" : "password"}
                  className="form-input"
                  placeholder="Enter your password"
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  autoComplete="current-password"
                  required
                />
                <button
                  type="button"
                  className="input-toggle-btn"
                  onClick={() => setShowPassword((prev) => !prev)}
                  aria-label={showPassword ? "Hide password" : "Show password"}
                >
                  {showPassword ? <EyeOff size={16} /> : <Eye size={16} />}
                </button>
              </div>
              {fieldErrors.password && <span className="field-error">{fieldErrors.password}</span>}
            </div>

            <button
              type="submit"
              className="btn btn-primary btn-pill auth-submit-btn"
              disabled={submitting}
            >
              <span>{submitting ? "Signing in..." : "Sign In to Dashboard"}</span>
              <ArrowRight size={16} />
            </button>
          </form>

          <div className="auth-footer-link">
            New to Autopay Manager? <Link to="/register">Create a free account</Link>
          </div>
        </div>
      </section>
    </div>
  );
}
