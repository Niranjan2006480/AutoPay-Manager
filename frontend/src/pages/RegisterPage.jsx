import React, { useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import BrandLogo from "../components/BrandLogo";
import {
  AlertCircle,
  ArrowRight,
  CheckCircle2,
  WalletCards,
} from "lucide-react";
import { api } from "../api/apiClient";

export default function RegisterPage({ onAuthSuccess, showToast }) {
  const navigate = useNavigate();
  const [fullName, setFullName] = useState("");
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [confirmPassword, setConfirmPassword] = useState("");
  const [error, setError] = useState("");
  const [fieldErrors, setFieldErrors] = useState({});
  const [submitting, setSubmitting] = useState(false);

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError("");
    setFieldErrors({});

    if (!fullName.trim()) {
      setFieldErrors({ fullName: "Full name is required" });
      return;
    }
    if (!email.trim()) {
      setFieldErrors({ email: "Email address is required" });
      return;
    }
    if (!password) {
      setFieldErrors({ password: "Password is required" });
      return;
    }
    if (password.length > 72) {
      setFieldErrors({ password: "Password must not exceed 72 characters" });
      return;
    }
    if (password !== confirmPassword) {
      setFieldErrors({ confirmPassword: "Passwords do not match" });
      return;
    }

    setSubmitting(true);
    try {
      const response = await api.register({
        fullName: fullName.trim(),
        email: email.trim().toLowerCase(),
        password,
      });
      onAuthSuccess(response.user);
      showToast(`Account created! Welcome, ${response.user.fullName}.`, "success");
      navigate("/", { replace: true });
    } catch (err) {
      setError(err.message || "Registration failed. Please review your details.");
      if (err.validationErrors) {
        setFieldErrors(err.validationErrors);
      }
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="auth-page">
      <section className="auth-hero">
        <div>
          <div style={{ display: "flex", alignItems: "center", gap: "0.8rem" }}>
            <BrandLogo size={46} />
            <div>
              <div style={{ fontWeight: 700, fontSize: "1.05rem", color: "#faf9f9" }}>
                Autopay Manager
              </div>
              <div style={{ fontSize: "0.75rem", color: "#bee3db" }}>
                Smart Mandate Vault
              </div>
            </div>
          </div>

          <h1 className="auth-hero-title">
            Build full visibility over your recurring bills in seconds.
          </h1>
          <p className="auth-hero-copy">
            Register once to organize every OTT subscription, fiber plan, EMI, or utility
            autopay mandate with strict per-user data isolation in MySQL.
          </p>

          <div className="auth-feature-list">
            <div className="auth-feature-item">
              <WalletCards size={18} color="#BEE3DB" />
              <span>Track UPI, Credit Card, Debit Card &amp; Bank Account mandates together</span>
            </div>
            <div className="auth-feature-item">
              <CheckCircle2 size={18} color="#FFD6BA" />
              <span>Pause active autopays anytime to automatically suspend pending alerts</span>
            </div>
          </div>
        </div>

        <div style={{ fontSize: "0.82rem", color: "#bee3db" }}>
          Secured with server-side HttpSession rotation, BCrypt hashing, and X-CSRF-TOKEN checks.
        </div>
      </section>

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
          <h2 className="auth-title">Create Account</h2>
          <p className="auth-subtitle">Start managing your recurring ₹ commitments.</p>

          {error && (
            <div className="alert-banner alert-error" role="alert">
              <AlertCircle size={18} style={{ flexShrink: 0, marginTop: "1px" }} />
              <span>{error}</span>
            </div>
          )}

          <form onSubmit={handleSubmit} noValidate>
            <div className="form-group">
              <label className="form-label" htmlFor="reg-name">
                Full Name
              </label>
              <input
                id="reg-name"
                type="text"
                className="form-input"
                placeholder="e.g. Aarav Sharma"
                value={fullName}
                onChange={(e) => setFullName(e.target.value)}
                required
              />
              {fieldErrors.fullName && <span className="field-error">{fieldErrors.fullName}</span>}
            </div>

            <div className="form-group">
              <label className="form-label" htmlFor="reg-email">
                Email Address
              </label>
              <input
                id="reg-email"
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
              <label className="form-label" htmlFor="reg-password">
                Password
              </label>
              <input
                id="reg-password"
                type="password"
                className="form-input"
                placeholder="Choose a strong password"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                autoComplete="new-password"
                required
              />
              {fieldErrors.password && <span className="field-error">{fieldErrors.password}</span>}
            </div>

            <div className="form-group">
              <label className="form-label" htmlFor="reg-confirm">
                Confirm Password
              </label>
              <input
                id="reg-confirm"
                type="password"
                className="form-input"
                placeholder="Re-enter your password"
                value={confirmPassword}
                onChange={(e) => setConfirmPassword(e.target.value)}
                autoComplete="new-password"
                required
              />
              {fieldErrors.confirmPassword && (
                <span className="field-error">{fieldErrors.confirmPassword}</span>
              )}
            </div>

            <button
              type="submit"
              className="btn btn-primary"
              style={{ width: "100%", marginTop: "0.5rem", padding: "0.72rem" }}
              disabled={submitting}
            >
              <span>{submitting ? "Creating account..." : "Create Account"}</span>
              <ArrowRight size={16} />
            </button>
          </form>

          <div className="auth-footer-link">
            Already registered? <Link to="/login">Sign in here</Link>
          </div>
        </div>
      </section>
    </div>
  );
}
