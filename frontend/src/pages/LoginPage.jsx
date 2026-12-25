import React, { useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import BrandLogo from "../components/BrandLogo";
import GoogleSignInButton from "../components/GoogleSignInButton";
import RecurringJourneyVisual from "../components/RecurringJourneyVisual";
import { AlertCircle, ArrowRight } from "lucide-react";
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

  const handleGoogleCredential = async (idToken) => {
    setError("");
    setFieldErrors({});
    setSubmitting(true);
    try {
      const response = await api.googleSignIn(idToken);
      onAuthSuccess(response.user);
      showToast(response.message || `Welcome, ${response.user.fullName}!`, "success");
      navigate("/", { replace: true });
    } catch (err) {
      setError(err.message || "Google sign-in failed.");
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="auth-page">
      {/* Left Animated Fintech Journey Showcase */}
      <section className="auth-hero">
        <div className="auth-ambient-orb auth-ambient-orb-1" aria-hidden="true" />
        <div className="auth-ambient-orb auth-ambient-orb-2" aria-hidden="true" />

        <div className="auth-hero-top">
          <Link to="/" className="auth-hero-brand auth-hero-brand-link" aria-label="Autopay Manager home">
            <BrandLogo variant="full" size={42} surface="dark" />
          </Link>

          <h1 className="auth-hero-title">
            Stay ahead of every recurring debit before it leaves your account.
          </h1>
          <p className="auth-hero-copy">
            Centralize UPI mandates, cards, and bank auto-debits in one calm workspace—with
            cycle normalization, smart reminders, and full lifecycle control.
          </p>
        </div>

        <RecurringJourneyVisual variant="login" />
      </section>

      {/* Right Sign-In Form */}
      <section className="auth-form-side">
        <div className="auth-card">
          <div className="auth-top-brand">
            <BrandLogo variant="full" size={40} />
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
              className="btn btn-primary btn-pill auth-submit-btn"
              disabled={submitting}
            >
              <span>{submitting ? "Signing in..." : "Sign In to Dashboard"}</span>
              <ArrowRight size={16} />
            </button>
          </form>

          <div style={{ display: "flex", alignItems: "center", gap: "0.75rem", margin: "1rem 0" }}>
            <span style={{ flex: 1, height: "1px", background: "var(--border-color)" }} />
            <span className="fs-xs text-secondary">OR</span>
            <span style={{ flex: 1, height: "1px", background: "var(--border-color)" }} />
          </div>

          <GoogleSignInButton
            text="continue_with"
            onCredential={handleGoogleCredential}
            onError={(msg) => setError(msg)}
            disabled={submitting}
          />

          <div className="auth-footer-link">
            New to Autopay Manager? <Link to="/register">Create a free account</Link>
          </div>
        </div>
      </section>
    </div>
  );
}
