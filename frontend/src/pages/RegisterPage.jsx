import React, { useMemo, useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import {
  AlertCircle,
  ArrowRight,
  CheckCircle2,
  Eye,
  EyeOff,
  ShieldCheck,
  WalletCards,
} from "lucide-react";
import { api } from "../api/apiClient";
import BrandLogo from "../components/BrandLogo";

function getPasswordStrength(value) {
  if (!value) return null;
  let score = 0;
  if (value.length >= 8) score += 1;
  if (/[A-Z]/.test(value) && /[a-z]/.test(value)) score += 1;
  if (/\d/.test(value)) score += 1;
  if (/[^A-Za-z0-9]/.test(value)) score += 1;

  if (score <= 1) return { label: "Weak", pct: 28, color: "#BE123C" };
  if (score === 2) return { label: "Fair", pct: 55, color: "#D97706" };
  if (score === 3) return { label: "Good", pct: 78, color: "#0284C7" };
  return { label: "Strong", pct: 100, color: "#047857" };
}

export default function RegisterPage({ onAuthSuccess, showToast }) {
  const navigate = useNavigate();
  const [fullName, setFullName] = useState("");
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [confirmPassword, setConfirmPassword] = useState("");
  const [showPassword, setShowPassword] = useState(false);
  const [showConfirm, setShowConfirm] = useState(false);
  const [error, setError] = useState("");
  const [fieldErrors, setFieldErrors] = useState({});
  const [submitting, setSubmitting] = useState(false);

  const strength = useMemo(() => getPasswordStrength(password), [password]);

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
<<<<<<< HEAD
          <Link to="/" className="auth-hero-brand auth-hero-brand-link" aria-label="Autopay Manager home">
            <BrandLogo variant="full" size={42} surface="dark" />
          </Link>
=======
          <div style={{ display: "flex", alignItems: "center", gap: "0.85rem" }}>
            <BrandLogo size={46} />
            <div>
              <div style={{ fontWeight: 700, fontSize: "1.06rem", color: "#F8FAFC" }}>
                Autopay Manager
              </div>
              <div style={{ fontSize: "0.76rem", color: "#5EEAD4", fontWeight: 600 }}>
                Smart Mandate Control
              </div>
            </div>
          </div>
>>>>>>> 32c9b694860aa3acaa5af55e240ea7cdcc8fe806

          <h1 className="auth-hero-title">
            Build complete visibility over your recurring bills in seconds.
          </h1>
          <p className="auth-hero-copy">
            Create your account to organize subscriptions, utilities, and recurring autopay
            mandates in one structured ledger with automated reminder alerts.
          </p>

          <div className="auth-feature-list">
            <div className="auth-feature-item">
<<<<<<< HEAD
              <WalletCards size={18} className="auth-feature-icon" />
              <span>Track UPI, Credit Card, Debit Card &amp; Bank Account mandates together</span>
=======
              <span className="auth-feature-icon">
                <WalletCards size={18} />
              </span>
              <div>
                <div style={{ fontWeight: 600, marginBottom: "0.15rem" }}>
                  Multi-Channel Tracking
                </div>
                <div style={{ fontSize: "0.81rem", color: "#CBD5E1" }}>
                  Organize UPI, Credit Card, Debit Card, and Bank Account mandates together.
                </div>
              </div>
>>>>>>> 32c9b694860aa3acaa5af55e240ea7cdcc8fe806
            </div>

            <div className="auth-feature-item">
<<<<<<< HEAD
              <CheckCircle2 size={18} className="auth-feature-icon" />
              <span>Pause active autopays anytime to automatically suspend pending alerts</span>
=======
              <span className="auth-feature-icon">
                <CheckCircle2 size={18} />
              </span>
              <div>
                <div style={{ fontWeight: 600, marginBottom: "0.15rem" }}>
                  Flexible Mandate Lifecycle
                </div>
                <div style={{ fontSize: "0.81rem", color: "#CBD5E1" }}>
                  Pause or resume active mandates anytime with automatic reminder synchronization.
                </div>
              </div>
>>>>>>> 32c9b694860aa3acaa5af55e240ea7cdcc8fe806
            </div>
          </div>
        </div>

<<<<<<< HEAD
        <div className="fs-sm text-mist">
          Secured with server-side HttpSession rotation, BCrypt hashing, and X-CSRF-TOKEN checks.
=======
        <div className="auth-hero-footer">
          <ShieldCheck size={16} color="#5EEAD4" />
          <span>Protected sessions and private per-account financial records</span>
>>>>>>> 32c9b694860aa3acaa5af55e240ea7cdcc8fe806
        </div>
      </section>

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

          <h2 className="auth-title">Create Account</h2>
          <p className="auth-subtitle">Start managing your recurring commitments.</p>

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
                placeholder="Enter your full name"
                value={fullName}
                onChange={(e) => setFullName(e.target.value)}
                autoComplete="name"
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
                placeholder="Enter your email address"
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
              <div className="input-with-toggle">
                <input
                  id="reg-password"
                  type={showPassword ? "text" : "password"}
                  className="form-input"
                  placeholder="Create a password"
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  autoComplete="new-password"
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
              {strength && (
                <div className="password-meter">
                  <div className="password-meter-track">
                    <div
                      className="password-meter-fill"
                      style={{ width: `${strength.pct}%`, backgroundColor: strength.color }}
                    />
                  </div>
                  <span className="password-meter-label" style={{ color: strength.color }}>
                    {strength.label}
                  </span>
                </div>
              )}
              {fieldErrors.password && <span className="field-error">{fieldErrors.password}</span>}
            </div>

            <div className="form-group">
              <label className="form-label" htmlFor="reg-confirm">
                Confirm Password
              </label>
              <div className="input-with-toggle">
                <input
                  id="reg-confirm"
                  type={showConfirm ? "text" : "password"}
                  className="form-input"
                  placeholder="Re-enter your password"
                  value={confirmPassword}
                  onChange={(e) => setConfirmPassword(e.target.value)}
                  autoComplete="new-password"
                  required
                />
                <button
                  type="button"
                  className="input-toggle-btn"
                  onClick={() => setShowConfirm((prev) => !prev)}
                  aria-label={showConfirm ? "Hide confirm password" : "Show confirm password"}
                >
                  {showConfirm ? <EyeOff size={16} /> : <Eye size={16} />}
                </button>
              </div>
              {fieldErrors.confirmPassword && (
                <span className="field-error">{fieldErrors.confirmPassword}</span>
              )}
            </div>

            <button
              type="submit"
              className="btn btn-primary btn-pill auth-submit-btn"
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
