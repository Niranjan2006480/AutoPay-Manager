import React, { useEffect, useState } from "react";
import { AlertCircle, Check, UserCheck } from "lucide-react";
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
      <div className="card card-loading">
        <div className="spinner" />
        <div>Loading account profile...</div>
      </div>
    );
  }

  return (
    <div>
      <div className="page-header">
        <div>
          <h1 className="page-title">Account Profile</h1>
          <p className="page-subtitle">Manage your personal account details.</p>
        </div>
      </div>

      <div style={{ maxWidth: "680px" }}>
        {/* Editable Profile Form */}
        <div className="card">
          <div className="card-header-row">
            <div>
              <h3 className="card-title inline-icon-label">
                <UserCheck size={18} className="text-accent" />
                <span>Personal Details</span>
              </h3>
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
                Primary sign-in email for your account.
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
      </div>
    </div>
  );
}
