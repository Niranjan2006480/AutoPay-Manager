import React, { useEffect, useState } from "react";
import { AlertCircle, Check, Lock, UserCheck } from "lucide-react";
import { api } from "../api/apiClient";
import { formatDateDisplay } from "../utils/formatters";

export default function ProfilePage({ user, onUserUpdated, onSessionExpired, showToast }) {
  const [profile, setProfile] = useState(user);
  const [fullName, setFullName] = useState(user?.fullName || "");
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState("");
  const [fieldError, setFieldError] = useState("");

  // Password change state
  const [currentPassword, setCurrentPassword] = useState("");
  const [newPassword, setNewPassword] = useState("");
  const [confirmPassword, setConfirmPassword] = useState("");
  const [pwError, setPwError] = useState("");
  const [pwSaving, setPwSaving] = useState(false);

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

  const handlePasswordChange = async (e) => {
    e.preventDefault();
    setPwError("");
    if (!currentPassword || !newPassword) {
      setPwError("Both current and new password are required.");
      return;
    }
    if (newPassword.length < 8) {
      setPwError("New password must be at least 8 characters long.");
      return;
    }
    if (newPassword !== confirmPassword) {
      setPwError("New password and confirmation do not match.");
      return;
    }
    setPwSaving(true);
    try {
      await api.changePassword({ currentPassword, newPassword });
      setCurrentPassword("");
      setNewPassword("");
      setConfirmPassword("");
      showToast("Password changed successfully.", "success");
    } catch (err) {
      if (err.status === 401) return onSessionExpired();
      setPwError(err.message || "Could not change password.");
    } finally {
      setPwSaving(false);
    }
  };

  useEffect(() => {
    if (!loading && window.location.hash === "#security") {
      const el = document.getElementById("security");
      if (el) el.scrollIntoView({ behavior: "smooth", block: "start" });
    }
  }, [loading]);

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
          <p className="page-subtitle">Manage your personal details and account password.</p>
        </div>
      </div>

      <div className="two-col">
        <div className="card">
          <div className="card-header-row">
            <h3 className="card-title inline-icon-label">
              <UserCheck size={18} className="text-accent" />
              <span>Personal Details</span>
            </h3>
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
              <span className="form-hint">Primary sign-in email for your account.</span>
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

        <div id="security" className="card" style={{ scrollMarginTop: "92px" }}>
          <div className="card-header-row">
            <h3 className="card-title inline-icon-label">
              <Lock size={18} className="text-accent" />
              <span>Security &amp; Privacy</span>
            </h3>
          </div>

          {pwError && (
            <div className="alert-banner alert-error">
              <AlertCircle size={17} />
              <span>{pwError}</span>
            </div>
          )}

          <form onSubmit={handlePasswordChange} noValidate>
            <div className="form-group">
              <label className="form-label" htmlFor="pw-current">
                Current Password
              </label>
              <input
                id="pw-current"
                type="password"
                className="form-input"
                value={currentPassword}
                onChange={(e) => setCurrentPassword(e.target.value)}
                autoComplete="current-password"
                required
              />
            </div>

            <div className="form-group">
              <label className="form-label" htmlFor="pw-new">
                New Password
              </label>
              <input
                id="pw-new"
                type="password"
                className="form-input"
                value={newPassword}
                onChange={(e) => setNewPassword(e.target.value)}
                placeholder="At least 8 characters"
                autoComplete="new-password"
                required
              />
            </div>

            <div className="form-group">
              <label className="form-label" htmlFor="pw-confirm">
                Confirm New Password
              </label>
              <input
                id="pw-confirm"
                type="password"
                className="form-input"
                value={confirmPassword}
                onChange={(e) => setConfirmPassword(e.target.value)}
                autoComplete="new-password"
                required
              />
            </div>

            <button type="submit" className="btn btn-primary" disabled={pwSaving}>
              <Lock size={15} />
              <span>{pwSaving ? "Updating..." : "Update Password"}</span>
            </button>
          </form>
        </div>
      </div>
    </div>
  );
}
