import React, { useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import BrandLogo from "../components/BrandLogo";
import {
  AlertCircle,
  ArrowRight,
  BellRing,
  CalendarClock,
  LockKeyhole,
} from "lucide-react";
import { api } from "../api/apiClient";

export default function LoginPage({ onAuthSuccess, showToast }) {
  const navigate = useNavigate();
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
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
      {/* Left Fintech Brand & Concept Showcase */}
      <section className="auth-hero">
        <div>
          <div style={{ display: "flex", alignItems: "center", gap: "0.8rem" }}>
            <BrandLogo size={46} />
            <div>
              <div style={{ fontWeight: 700, fontSize: "1.05rem", color: "#faf9f9" }}>
                Autopay Manager
              </div>
              <div style={{ fontSize: "0.75rem", color: "#bee3db" }}>
                Personal Recurring Finance Control
              </div>
            </div>
          </div>

          <h1 className="auth-hero-title">
            Stay ahead of every recurring debit before it leaves your account.
          </h1>
          <p className="auth-hero-copy">
            Centralize UPI mandates, cards, and bank auto-debits in one place—with instant
            monthly ₹ spend normalization, pause/resume control, and automated 9:00 AM IST
            reminder alerts.
          </p>

          <div className="auth-feature-list">
            <div className="auth-feature-item">
              <CalendarClock size={18} color="#BEE3DB" />
              <span>Tracks Weekly, Monthly, Quarterly &amp; Yearly mandates in normalized ₹/month</span>
            </div>
            <div className="auth-feature-item">
              <BellRing size={18} color="#FFD6BA" />
              <span>Automatic 7-day, 1-day &amp; Payment-day alerts managed daily at 9:00 AM IST</span>
            </div>
            <div className="auth-feature-item">
              <LockKeyhole size={18} color="#BEE3DB" />
              <span>BCrypt password hashing, HttpOnly sessions &amp; per-session CSRF protection</span>
            </div>
          </div>
        </div>

        <div className="mandate-preview-card" style={{ marginBottom: 0 }}>
          <div className="mandate-chip-row">
            <span className="mandate-kicker">SAMPLE MANDATE FLOW</span>
            <span className="badge badge-success">
              <span className="badge-dot" />
              ACTIVE
            </span>
          </div>
          <div className="mandate-merchant">Smart Recurring Vault</div>
          <div className="mandate-amount-row">
            <span className="mandate-amount num">₹1,499.00</span>
            <span className="mandate-cycle">/ Monthly Mandate</span>
          </div>
          <div className="mandate-meta-grid">
            <div>
              <div className="mandate-meta-label">REMINDER SCHEDULE</div>
              <div>T-7d • T-1d • Due Day</div>
            </div>
            <div>
              <div className="mandate-meta-label">LIFECYCLE CONTROL</div>
              <div>Pause • Resume • Ledger</div>
            </div>
          </div>
        </div>
      </section>

      {/* Right Sign-In Form */}
      <section className="auth-form-side">
        <div className="auth-card">
          <div className="auth-top-brand">
            <BrandLogo size={38} />
            <div>
              <div style={{ fontWeight: 700, fontSize: "0.95rem", color: "#3d4354" }}>
                Autopay Manager
              </div>
              <div style={{ fontSize: "0.72rem", color: "#6c7386" }}>
                Smart Mandate Control
              </div>
            </div>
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
                placeholder="you@example.com"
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
              <input
                id="login-password"
                type="password"
                className="form-input"
                placeholder="Enter your password"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                autoComplete="current-password"
                required
              />
              {fieldErrors.password && <span className="field-error">{fieldErrors.password}</span>}
            </div>

            <button
              type="submit"
              className="btn btn-primary"
              style={{ width: "100%", marginTop: "0.5rem", padding: "0.72rem" }}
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
