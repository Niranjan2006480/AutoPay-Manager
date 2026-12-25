import React, { useCallback, useEffect, useState } from "react";
import { Link, useSearchParams } from "react-router-dom";
import {
  AlertCircle,
  Check,
  Link2,
  Mail,
  RefreshCw,
  Settings,
  ShieldCheck,
  SlidersHorizontal,
  Sparkles,
  Unlink,
} from "lucide-react";
import { api } from "../api/apiClient";
import GoogleSignInButton from "../components/GoogleSignInButton";
import StatusBadge from "../components/StatusBadge";
import { CURRENCIES, formatDateDisplay, TIMEZONES } from "../utils/formatters";

export default function SettingsPage({ onSessionExpired, showToast }) {
  const [searchParams, setSearchParams] = useSearchParams();
  const [form, setForm] = useState({
    reminderDaysCsv: "7,1,0",
    defaultCurrency: "INR",
    timezoneId: "Asia/Kolkata",
    highSpendThreshold: "10000.00",
    inAppNotificationsEnabled: true,
    overdueAlertsEnabled: true,
    trialRemindersEnabled: true,
  });
  const [providers, setProviders] = useState({
    passwordLoginEnabled: true,
    googleLinked: false,
    googleEmail: null,
  });
  const [gmailStatus, setGmailStatus] = useState(null);
  const [syncHistory, setSyncHistory] = useState([]);
  const [daysBack, setDaysBack] = useState("90");
  const [deleteOnDisconnect, setDeleteOnDisconnect] = useState(false);

  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [syncing, setSyncing] = useState(false);
  const [connectingGmail, setConnectingGmail] = useState(false);
  const [disconnecting, setDisconnecting] = useState(false);
  const [error, setError] = useState("");
  const [connError, setConnError] = useState("");

  const loadAll = useCallback(async () => {
    setLoading(true);
    try {
      const [pref, prov, gmail, hist] = await Promise.all([
        api.getPreferences(),
        api.getMyProviders ? api.getMyProviders().catch(() => null) : Promise.resolve(null),
        api.getGmailStatus ? api.getGmailStatus().catch(() => null) : Promise.resolve(null),
        api.getGmailHistory ? api.getGmailHistory().catch(() => []) : Promise.resolve([]),
      ]);
      setForm({
        reminderDaysCsv: pref.reminderDaysCsv || "7,1,0",
        defaultCurrency: pref.defaultCurrency || "INR",
        timezoneId: pref.timezoneId || "Asia/Kolkata",
        highSpendThreshold: String(pref.highSpendThreshold ?? "10000.00"),
        inAppNotificationsEnabled: Boolean(pref.inAppNotificationsEnabled),
        overdueAlertsEnabled: Boolean(pref.overdueAlertsEnabled),
        trialRemindersEnabled: Boolean(pref.trialRemindersEnabled),
      });
      if (prov) setProviders(prov);
      if (gmail) {
        setGmailStatus(gmail);
        if (gmail.syncDaysBack) setDaysBack(String(gmail.syncDaysBack));
      }
      if (Array.isArray(hist)) setSyncHistory(hist);
    } catch (err) {
      if (err.status === 401) return onSessionExpired();
      setError(err.message || "Could not load settings.");
    } finally {
      setLoading(false);
    }
  }, [onSessionExpired]);

  useEffect(() => {
    loadAll();
  }, [loadAll]);

  // Handle Gmail OAuth callback query parameters (?gmail=connected or ?gmail=error&reason=...)
  useEffect(() => {
    const gmailParam = searchParams.get("gmail");
    if (!gmailParam) return;
    if (gmailParam === "connected") {
      showToast("Gmail connected successfully for read-only subscription discovery!", "success");
    } else if (gmailParam === "error") {
      const reason = searchParams.get("reason") || "Gmail authorization failed.";
      setConnError(reason);
      showToast(reason, "error");
    }
    searchParams.delete("gmail");
    searchParams.delete("reason");
    setSearchParams(searchParams, { replace: true });
  }, [searchParams, setSearchParams, showToast]);

  // Scroll to Connected Accounts when navigated via profile menu
  useEffect(() => {
    if (!loading && searchParams.get("section") === "connected-accounts") {
      const el = document.getElementById("connected-accounts");
      if (el) el.scrollIntoView({ behavior: "smooth", block: "start" });
    }
  }, [loading, searchParams]);

  const handleSave = async (e) => {
    e.preventDefault();
    setError("");
    const threshold = Number(form.highSpendThreshold);
    if (Number.isNaN(threshold) || threshold <= 0) {
      setError("High spend threshold must be greater than zero.");
      return;
    }
    setSaving(true);
    try {
      const updated = await api.updatePreferences({
        ...form,
        highSpendThreshold: threshold,
      });
      setForm({
        reminderDaysCsv: updated.reminderDaysCsv,
        defaultCurrency: updated.defaultCurrency,
        timezoneId: updated.timezoneId,
        highSpendThreshold: String(updated.highSpendThreshold),
        inAppNotificationsEnabled: Boolean(updated.inAppNotificationsEnabled),
        overdueAlertsEnabled: Boolean(updated.overdueAlertsEnabled),
        trialRemindersEnabled: Boolean(updated.trialRemindersEnabled),
      });
      showToast("Settings saved successfully!", "success");
    } catch (err) {
      if (err.status === 401) return onSessionExpired();
      setError(err.message || "Failed to save settings.");
    } finally {
      setSaving(false);
    }
  };

  const handleLinkGoogle = async (idToken) => {
    setConnError("");
    try {
      const updated = await api.linkGoogleAccount(idToken);
      setProviders(updated);
      showToast("Google account linked for Sign-In!", "success");
    } catch (err) {
      if (err.status === 401) return onSessionExpired();
      setConnError(err.message || "Could not link Google account.");
    }
  };

  const handleUnlinkGoogle = async () => {
    setConnError("");
    try {
      const updated = await api.unlinkGoogleAccount();
      setProviders(updated);
      showToast("Google Sign-In unlinked.", "info");
    } catch (err) {
      if (err.status === 401) return onSessionExpired();
      setConnError(err.message || "Could not unlink Google account.");
    }
  };

  const handleConnectGmail = async () => {
    setConnError("");
    setConnectingGmail(true);
    try {
      const res = await api.getGmailConnectUrl();
      if (res?.authorizationUrl) {
        window.location.href = res.authorizationUrl;
      }
    } catch (err) {
      if (err.status === 401) return onSessionExpired();
      setConnError(err.message || "Could not start Gmail authorization.");
      setConnectingGmail(false);
    }
  };

  const handleSyncGmail = async () => {
    setConnError("");
    setSyncing(true);
    try {
      const res = await api.syncGmail(Number(daysBack || 90));
      if (res.status === "SUCCESS") {
        showToast(
          `Gmail sync complete: ${res.detectionsCreated} new detection(s), ${res.duplicatesSkipped} duplicate(s) skipped.`,
          "success"
        );
      } else {
        setConnError(res.error || `Sync ended with status: ${res.status}`);
      }
      await loadAll();
    } catch (err) {
      if (err.status === 401) return onSessionExpired();
      setConnError(err.message || "Gmail sync failed.");
    } finally {
      setSyncing(false);
    }
  };

  const handleDisconnectGmail = async () => {
    setConnError("");
    setDisconnecting(true);
    try {
      const res = await api.disconnectGmail(deleteOnDisconnect);
      setGmailStatus(res);
      if (deleteOnDisconnect) setSyncHistory([]);
      showToast("Gmail disconnected and stored tokens revoked/deleted.", "info");
    } catch (err) {
      if (err.status === 401) return onSessionExpired();
      setConnError(err.message || "Failed to disconnect Gmail.");
    } finally {
      setDisconnecting(false);
    }
  };

  if (loading) {
    return (
      <div className="card card-loading">
        <div className="spinner" />
        <div>Loading settings and connected accounts...</div>
      </div>
    );
  }

  return (
    <div>
      <div className="page-header">
        <div>
          <div className="page-eyebrow">
            <Settings size={14} /> Preferences &amp; Integrations
          </div>
          <h1 className="page-title">Settings</h1>
          <p className="page-subtitle">
            Manage connected Google accounts, read-only Gmail discovery, reminder intervals, and alert thresholds.
          </p>
        </div>
      </div>

      {/* Connected Accounts Section */}
      <div id="connected-accounts" className="card" style={{ marginBottom: "1.25rem", scrollMarginTop: "92px" }}>
        <div className="card-header-row">
          <div>
            <h3 className="card-title inline-icon-label">
              <Link2 size={17} className="text-accent" />
              <span>Connected Accounts</span>
            </h3>
            <p className="card-subtitle">
              Google Sign-In and Gmail OAuth are independent integrations.
            </p>
          </div>
          <Link to="/discovery" className="btn btn-sm btn-secondary">
            <Sparkles size={14} /> Subscription Discovery
          </Link>
        </div>

        {connError && (
          <div className="alert-banner alert-error" style={{ marginBottom: "1rem" }}>
            <AlertCircle size={17} />
            <span>{connError}</span>
          </div>
        )}

        <div className="two-col" style={{ gap: "1rem" }}>
          {/* Google Sign-In Identity Linking */}
          <div style={{ padding: "1.1rem", borderRadius: "14px", border: "1px solid var(--border-color)", background: "var(--surface-subtle)" }}>
            <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", marginBottom: "0.5rem" }}>
              <strong className="inline-icon-label">
                <ShieldCheck size={16} className="text-accent" /> Google Sign-In
              </strong>
              <StatusBadge status={providers.googleLinked ? "ACTIVE" : "PAUSED"} label={providers.googleLinked ? "LINKED" : "NOT LINKED"} />
            </div>
            <p className="fs-sm text-secondary" style={{ margin: "0 0 0.85rem" }}>
              {providers.googleLinked
                ? `Linked to ${providers.googleEmail || "your Google account"} for one-click sign-in.`
                : "Link your Google identity to sign in faster without changing your email/password login."}
            </p>
            {providers.googleLinked ? (
              <button
                type="button"
                className="btn btn-sm btn-danger-soft"
                onClick={handleUnlinkGoogle}
                disabled={!providers.passwordLoginEnabled}
                title={!providers.passwordLoginEnabled ? "Set a password in Profile before unlinking Google" : "Unlink Google Sign-In"}
              >
                <Unlink size={13} /> Unlink Google
              </button>
            ) : (
              <GoogleSignInButton
                text="continue_with"
                onCredential={handleLinkGoogle}
                onError={(msg) => setConnError(msg)}
              />
            )}
          </div>

          {/* Gmail OAuth Connection (gmail.readonly) */}
          <div style={{ padding: "1.1rem", borderRadius: "14px", border: "1px solid var(--border-color)", background: "var(--surface-subtle)" }}>
            <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", marginBottom: "0.5rem" }}>
              <strong className="inline-icon-label">
                <Mail size={16} className="text-accent" /> Gmail Subscription Discovery
              </strong>
              <StatusBadge
                status={
                  gmailStatus?.connected
                    ? "ACTIVE"
                    : gmailStatus?.connectionStatus === "REAUTH_REQUIRED"
                    ? "WARNING"
                    : "PAUSED"
                }
                label={gmailStatus?.connectionStatus || "DISCONNECTED"}
              />
            </div>

            {gmailStatus?.connected ? (
              <>
                <div className="fs-sm" style={{ marginBottom: "0.35rem" }}>
                  Connected account: <strong>{gmailStatus.googleEmail || "Authorized Gmail"}</strong>
                </div>
                <div className="fs-xs text-secondary" style={{ marginBottom: "0.75rem" }}>
                  Scope: <code>gmail.readonly</code> · Last sync:{" "}
                  {gmailStatus.lastSuccessfulSyncAt ? formatDateDisplay(gmailStatus.lastSuccessfulSyncAt) : "Never"}
                </div>
                <div style={{ display: "flex", gap: "0.5rem", flexWrap: "wrap", alignItems: "center", marginBottom: "0.65rem" }}>
                  <select
                    className="form-select"
                    style={{ width: "auto", padding: "0.35rem 0.6rem", fontSize: "0.82rem" }}
                    value={daysBack}
                    onChange={(e) => setDaysBack(e.target.value)}
                    aria-label="Sync date range"
                  >
                    <option value="30">Last 30 days</option>
                    <option value="90">Last 90 days</option>
                    <option value="180">Last 180 days</option>
                    <option value="365">Last 365 days</option>
                  </select>
                  <button type="button" className="btn btn-sm btn-primary" onClick={handleSyncGmail} disabled={syncing}>
                    <RefreshCw size={13} /> {syncing ? "Syncing..." : "Sync Now"}
                  </button>
                  <button type="button" className="btn btn-sm btn-danger-soft" onClick={handleDisconnectGmail} disabled={disconnecting}>
                    <Unlink size={13} /> {disconnecting ? "Disconnecting..." : "Disconnect Gmail"}
                  </button>
                </div>
                <label className="fs-xs text-secondary" style={{ display: "flex", alignItems: "center", gap: "0.4rem", cursor: "pointer" }}>
                  <input
                    type="checkbox"
                    checked={deleteOnDisconnect}
                    onChange={(e) => setDeleteOnDisconnect(e.target.checked)}
                  />
                  Also delete saved detections &amp; sync history on disconnect
                </label>
              </>
            ) : (
              <>
                <p className="fs-sm text-secondary" style={{ margin: "0 0 0.85rem" }}>
                  Read-only access (<code>gmail.readonly</code>) to discover subscription receipts, renewal alerts, free trials, and price changes. Refresh tokens are encrypted with AES-256-GCM.
                </p>
                {gmailStatus?.lastSyncError && (
                  <div className="fs-xs text-error" style={{ marginBottom: "0.55rem" }}>
                    {gmailStatus.lastSyncError}
                  </div>
                )}
                <button
                  type="button"
                  className="btn btn-sm btn-primary"
                  onClick={handleConnectGmail}
                  disabled={connectingGmail || !gmailStatus?.configured}
                >
                  <Mail size={14} /> {connectingGmail ? "Redirecting..." : "Connect Gmail"}
                </button>
                {!gmailStatus?.configured && (
                  <div className="fs-xs text-secondary" style={{ marginTop: "0.5rem" }}>
                    Requires <code>GOOGLE_CLIENT_ID</code>, <code>GOOGLE_CLIENT_SECRET</code>, and{" "}
                    <code>GOOGLE_TOKEN_ENCRYPTION_KEY</code>.
                  </div>
                )}
              </>
            )}
          </div>
        </div>

        {/* Recent Sync History */}
        {syncHistory.length > 0 && (
          <div style={{ marginTop: "1rem" }}>
            <div className="fs-xs fw-700 text-secondary" style={{ marginBottom: "0.45rem" }}>RECENT GMAIL SYNC HISTORY</div>
            <div className="table-wrap">
              <table className="data-table">
                <thead>
                  <tr>
                    <th>Type</th>
                    <th>Status</th>
                    <th>Scanned</th>
                    <th>Detected</th>
                    <th>Duplicates Skipped</th>
                    <th>Date</th>
                  </tr>
                </thead>
                <tbody>
                  {syncHistory.slice(0, 5).map((h) => (
                    <tr key={h.id}>
                      <td>{h.syncType}</td>
                      <td><StatusBadge status={h.status === "SUCCESS" ? "ACTIVE" : "WARNING"} label={h.status} /></td>
                      <td className="num">{h.messagesScanned}</td>
                      <td className="num fw-700">{h.detectionsCreated}</td>
                      <td className="num">{h.duplicatesSkipped}</td>
                      <td>{formatDateDisplay(h.startedAt)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </div>
        )}
      </div>

      {/* Reminder & Billing Preferences */}
      <div className="card" style={{ maxWidth: "720px" }}>
        <div className="card-header-row">
          <h3 className="card-title inline-icon-label">
            <SlidersHorizontal size={17} className="text-accent" />
            <span>Notification &amp; Billing Preferences</span>
          </h3>
        </div>

        {error && (
          <div className="alert-banner alert-error">
            <AlertCircle size={17} />
            <span>{error}</span>
          </div>
        )}

        <form onSubmit={handleSave}>
          <div className="form-group">
            <label className="form-label" htmlFor="pref-days">
              Reminder Intervals (comma-separated days before due date)
            </label>
            <input
              id="pref-days"
              type="text"
              className="form-input mono"
              value={form.reminderDaysCsv}
              onChange={(e) => setForm({ ...form, reminderDaysCsv: e.target.value })}
              placeholder="e.g. 7,3,1,0"
              required
            />
            <span className="form-hint">
              Default is <code>7,1,0</code> (7 days before, 1 day before, payment day). Try{" "}
              <code>7,3,1,0</code> to also get a 3-day alert.
            </span>
          </div>

          <div className="form-grid" style={{ marginBottom: "0.9rem" }}>
            <div className="form-group">
              <label className="form-label" htmlFor="pref-currency">Default Currency</label>
              <select
                id="pref-currency"
                className="form-select"
                value={form.defaultCurrency}
                onChange={(e) => setForm({ ...form, defaultCurrency: e.target.value })}
              >
                {CURRENCIES.map((c) => <option key={c} value={c}>{c}</option>)}
              </select>
            </div>

            <div className="form-group">
              <label className="form-label" htmlFor="pref-tz">Timezone</label>
              <select
                id="pref-tz"
                className="form-select"
                value={form.timezoneId}
                onChange={(e) => setForm({ ...form, timezoneId: e.target.value })}
              >
                {TIMEZONES.map((tz) => <option key={tz} value={tz}>{tz}</option>)}
              </select>
            </div>
          </div>

          <div className="form-group">
            <label className="form-label" htmlFor="pref-threshold">
              High Monthly Spend Alert Threshold ({form.defaultCurrency})
            </label>
            <input
              id="pref-threshold"
              type="number"
              step="0.01"
              min="1"
              className="form-input num"
              value={form.highSpendThreshold}
              onChange={(e) => setForm({ ...form, highSpendThreshold: e.target.value })}
              required
            />
          </div>

          <div style={{ display: "grid", gap: "0.65rem", marginBottom: "1.35rem" }}>
            <label style={{ display: "flex", alignItems: "center", gap: "0.6rem", cursor: "pointer" }}>
              <input
                type="checkbox"
                checked={form.inAppNotificationsEnabled}
                onChange={(e) => setForm({ ...form, inAppNotificationsEnabled: e.target.checked })}
              />
              <span>Enable in-app notifications inbox</span>
            </label>
            <label style={{ display: "flex", alignItems: "center", gap: "0.6rem", cursor: "pointer" }}>
              <input
                type="checkbox"
                checked={form.overdueAlertsEnabled}
                onChange={(e) => setForm({ ...form, overdueAlertsEnabled: e.target.checked })}
              />
              <span>Generate overdue payment alerts</span>
            </label>
            <label style={{ display: "flex", alignItems: "center", gap: "0.6rem", cursor: "pointer" }}>
              <input
                type="checkbox"
                checked={form.trialRemindersEnabled}
                onChange={(e) => setForm({ ...form, trialRemindersEnabled: e.target.checked })}
              />
              <span>Generate free trial expiry reminders</span>
            </label>
          </div>

          <button type="submit" className="btn btn-primary" disabled={saving}>
            <Check size={16} />
            <span>{saving ? "Saving..." : "Save Preferences"}</span>
          </button>
        </form>
      </div>
    </div>
  );
}
