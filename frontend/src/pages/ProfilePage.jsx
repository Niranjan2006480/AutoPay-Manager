import React, { useEffect, useState } from "react";
<<<<<<< HEAD
import { AlertCircle, Check, UserCheck } from "lucide-react";
=======
import { AlertCircle, Check, Lock, RotateCcw, ShieldCheck, UserCheck } from "lucide-react";
>>>>>>> 32c9b694860aa3acaa5af55e240ea7cdcc8fe806
import { api } from "../api/apiClient";
import { formatDateDisplay } from "../utils/formatters";

export default function ProfilePage({ user, onUserUpdated, onSessionExpired, showToast }) {
  const [profile, setProfile] = useState(user);
  const [fullName, setFullName] = useState(user?.fullName || "");
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState("");
  const [fieldError, setFieldError] = useState("");

  useEffect(() => {
    let active = true;
    async function loadProfile() {
      setLoading(true);
      try {
        const freshUser = await api.getCurrentUser();
        if (!active) return;
        setProfile(freshUser);
        setFullName(freshUser.fullName || "");
        onUserUpdated(freshUser);
      } catch (err) {
        if (err.status === 401) {
          onSessionExpired();
          return;
        }
        showToast(err.message || "Failed to load profile", "error");
      } finally {
        if (active) setLoading(false);
      }
    }
    loadProfile();
    return () => {
      active = false;
    };
  }, [onSessionExpired, onUserUpdated, showToast]);

  const handleSave = async (e) => {
    e.preventDefault();
    setError("");
    setFieldError("");

    const trimmed = fullName.trim();
    if (!trimmed) {
      setFieldError("Full name is required.");
      return;
    }

    setSaving(true);
    try {
      const updated = await api.updateProfile({ fullName: trimmed });
      setProfile(updated);
      setFullName(updated.fullName);
      onUserUpdated(updated);
      showToast("Profile full name updated successfully.", "success");
    } catch (err) {
      if (err.status === 401) return onSessionExpired();
      setError(err.message || "Could not update profile.");
      if (err.validationErrors?.fullName) {
        setFieldError(err.validationErrors.fullName);
      }
    } finally {
      setSaving(false);
    }
  };

  if (loading && !profile) {
    return (
<<<<<<< HEAD
      <div className="card card-loading">
        <div className="spinner" />
=======
      <div className="card loading-card">
        <div className="spinner" style={{ margin: "0 auto 0.75rem" }} />
>>>>>>> 32c9b694860aa3acaa5af55e240ea7cdcc8fe806
        <div>Loading account profile...</div>
      </div>
    );
  }

  const initials = (profile?.fullName || "User")
    .trim()
    .split(/\s+/)
    .map((part) => part[0])
    .join("")
    .slice(0, 2)
    .toUpperCase();

  const isDirty = fullName.trim() !== (profile?.fullName || "").trim();

  return (
    <div>
      <div className="page-header">
        <div>
          <h1 className="page-title">Account Profile</h1>
<<<<<<< HEAD
          <p className="page-subtitle">Manage your personal account details.</p>
=======
          <p className="page-subtitle">
            Manage your account identity and review active security protections.
          </p>
>>>>>>> 32c9b694860aa3acaa5af55e240ea7cdcc8fe806
        </div>
      </div>

      <div style={{ maxWidth: "680px" }}>
        {/* Editable Profile Form */}
        <div className="card">
          <div className="card-header-row">
            <div>
<<<<<<< HEAD
              <h3 className="card-title inline-icon-label">
                <UserCheck size={18} className="text-accent" />
                <span>Personal Details</span>
              </h3>
=======
              <h3
                className="card-title"
                style={{ display: "flex", alignItems: "center", gap: "0.45rem" }}
              >
                <UserCheck size={18} color="#0F766E" />
                <span>Personal Details</span>
              </h3>
              <p className="card-subtitle">Verified account identity and profile details</p>
            </div>
            {profile?.id && <span className="badge badge-info">Account #{profile.id}</span>}
          </div>

          <div className="profile-banner">
            <div className="profile-avatar-lg">{initials || "U"}</div>
            <div style={{ minWidth: 0 }}>
              <div style={{ fontWeight: 700, fontSize: "1rem", color: "var(--text-primary)" }}>
                {profile?.fullName || "Account Holder"}
              </div>
              <div
                style={{
                  fontSize: "0.82rem",
                  color: "var(--text-muted)",
                  overflow: "hidden",
                  textOverflow: "ellipsis",
                }}
              >
                {profile?.email || ""}
              </div>
>>>>>>> 32c9b694860aa3acaa5af55e240ea7cdcc8fe806
            </div>
          </div>

          {error && (
            <div className="alert-banner alert-error">
              <AlertCircle size={17} />
              <span>{error}</span>
            </div>
          )}

          <form onSubmit={handleSave} noValidate>
            <div className="form-group">
              <label className="form-label" htmlFor="profile-fullname">
                Full Name
              </label>
              <input
                id="profile-fullname"
                type="text"
                className="form-input"
                value={fullName}
                onChange={(e) => setFullName(e.target.value)}
                required
              />
              {fieldError && <span className="field-error">{fieldError}</span>}
            </div>

            <div className="form-group">
              <label className="form-label" htmlFor="profile-email">
                Registered Email Address
              </label>
              <input
                id="profile-email"
                type="email"
                className="form-input"
                value={profile?.email || ""}
                disabled
              />
              <span className="form-hint">
<<<<<<< HEAD
                Primary sign-in email for your account.
=======
                Your primary login email cannot be changed to preserve account integrity.
>>>>>>> 32c9b694860aa3acaa5af55e240ea7cdcc8fe806
              </span>
            </div>

            <div className="form-group">
              <label className="form-label" htmlFor="profile-created">
                Member Since
              </label>
              <input
                id="profile-created"
                type="text"
                className="form-input"
                value={formatDateDisplay(profile?.createdAt)}
                disabled
              />
            </div>

            <div className="action-row">
              <button type="submit" className="btn btn-primary" disabled={saving}>
                <Check size={16} />
                <span>{saving ? "Saving..." : "Update Full Name"}</span>
              </button>
              {isDirty && (
                <button
                  type="button"
                  className="btn btn-secondary"
                  onClick={() => {
                    setFullName(profile?.fullName || "");
                    setFieldError("");
                  }}
                >
                  <RotateCcw size={15} />
                  <span>Reset</span>
                </button>
              )}
            </div>
          </form>
        </div>
<<<<<<< HEAD
=======

        {/* Security Status Card */}
        <div className="card">
          <div className="card-header-row">
            <div>
              <h3
                className="card-title"
                style={{ display: "flex", alignItems: "center", gap: "0.45rem" }}
              >
                <ShieldCheck size={18} color="#0F766E" />
                <span>Session &amp; Security Controls</span>
              </h3>
              <p className="card-subtitle">Active safeguards protecting your financial workspace</p>
            </div>
          </div>

          <div className="timeline-list">
            <div className="timeline-item">
              <div>
                <div style={{ fontWeight: 600, fontSize: "0.88rem" }}>
                  Encrypted Credential Storage
                </div>
                <div className="merchant-sub">
                  Your password is securely hashed with strong one-way salting and never exposed.
                </div>
              </div>
              <span className="badge badge-success">ACTIVE</span>
            </div>

            <div className="timeline-item">
              <div>
                <div style={{ fontWeight: 600, fontSize: "0.88rem" }}>
                  Protected Sign-In Session
                </div>
                <div className="merchant-sub">
                  Sessions rotate automatically upon login and expire after 30 minutes of inactivity.
                </div>
              </div>
              <span className="badge badge-success">PROTECTED</span>
            </div>

            <div className="timeline-item">
              <div>
                <div style={{ fontWeight: 600, fontSize: "0.88rem" }}>
                  Request Forgery Safeguard
                </div>
                <div className="merchant-sub">
                  Every account modification requires a verified session security token.
                </div>
              </div>
              <span className="badge badge-success">ENFORCED</span>
            </div>

            <div className="timeline-item">
              <div>
                <div
                  style={{
                    fontWeight: 600,
                    fontSize: "0.88rem",
                    display: "flex",
                    alignItems: "center",
                    gap: "0.35rem",
                  }}
                >
                  <Lock size={14} color="#0F766E" />
                  <span>Private Account Isolation</span>
                </div>
                <div className="merchant-sub">
                  Your mandates, transactions, and reminders remain strictly scoped to your account.
                </div>
              </div>
              <span className="badge badge-info">VERIFIED</span>
            </div>
          </div>
        </div>
>>>>>>> 32c9b694860aa3acaa5af55e240ea7cdcc8fe806
      </div>
    </div>
  );
}
