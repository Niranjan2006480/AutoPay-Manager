import React, { useEffect, useState } from "react";
import { AlertCircle, Check, Lock, ShieldCheck, UserCheck } from "lucide-react";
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
      <div className="card" style={{ padding: "3rem", textAlign: "center" }}>
        <div className="spinner" style={{ margin: "0 auto 0.75rem" }} />
        <div>Loading account profile...</div>
      </div>
    );
  }

  return (
    <div>
      <div className="page-header">
        <div>
          <h1 className="page-title">Account Profile</h1>
          <p className="page-subtitle">
            Manage your display name and review session security protections.
          </p>
        </div>
      </div>

      <div className="two-col">
        {/* Editable Profile Form */}
        <div className="card">
          <div className="card-header-row">
            <div>
              <h3 className="card-title" style={{ display: "flex", alignItems: "center", gap: "0.45rem" }}>
                <UserCheck size={18} color="#555B6E" />
                <span>Personal Details</span>
              </h3>
              <p className="card-subtitle">Connected to GET / PUT /api/users/me</p>
            </div>
            <span className="badge badge-info">User #{profile?.id}</span>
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
                Email identity is locked to protect ownership links and login credentials.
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

            <button type="submit" className="btn btn-primary" disabled={saving}>
              <Check size={16} />
              <span>{saving ? "Saving..." : "Update Full Name"}</span>
            </button>
          </form>
        </div>

        {/* Security Status Card */}
        <div className="card">
          <div className="card-header-row">
            <div>
              <h3 className="card-title" style={{ display: "flex", alignItems: "center", gap: "0.45rem" }}>
                <ShieldCheck size={18} color="#89B0AE" />
                <span>Session &amp; Data Protection</span>
              </h3>
              <p className="card-subtitle">Active server-side controls protecting this account</p>
            </div>
          </div>

          <div className="timeline-list">
            <div className="timeline-item">
              <div>
                <div style={{ fontWeight: 600, fontSize: "0.88rem" }}>BCrypt Credential Storage</div>
                <div className="merchant-sub">
                  Passwords are salted &amp; hashed via BCryptPasswordEncoder and never returned in DTOs.
                </div>
              </div>
              <span className="badge badge-success">ACTIVE</span>
            </div>

            <div className="timeline-item">
              <div>
                <div style={{ fontWeight: 600, fontSize: "0.88rem" }}>HttpOnly Cookie Session</div>
                <div className="merchant-sub">
                  Server-side HttpSession rotates on login/register with a 30-minute idle timeout.
                </div>
              </div>
              <span className="badge badge-success">ROTATED</span>
            </div>

            <div className="timeline-item">
              <div>
                <div style={{ fontWeight: 600, fontSize: "0.88rem" }}>Per-Session CSRF Guard</div>
                <div className="merchant-sub">
                  Every POST, PUT, PATCH, and DELETE validates X-CSRF-TOKEN in constant time.
                </div>
              </div>
              <span className="badge badge-success">ENFORCED</span>
            </div>

            <div className="timeline-item">
              <div>
                <div style={{ fontWeight: 600, fontSize: "0.88rem", display: "flex", alignItems: "center", gap: "0.35rem" }}>
                  <Lock size={14} color="#555B6E" />
                  <span>Ownership Isolation</span>
                </div>
                <div className="merchant-sub">
                  All autopays, transactions, and reminders derive userId exclusively from HttpSession.
                </div>
              </div>
              <span className="badge badge-info">VERIFIED</span>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}
