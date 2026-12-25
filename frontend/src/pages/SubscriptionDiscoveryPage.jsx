import React, { useCallback, useEffect, useState } from "react";
import { Link } from "react-router-dom";
import {
  AlertTriangle,
  Check,
  CheckCircle2,
  Edit3,
  Eye,
  Mail,
  RefreshCw,
  Search,
  Sparkles,
  XCircle,
} from "lucide-react";
import { api } from "../api/apiClient";
import Modal from "../components/Modal";
import StatusBadge from "../components/StatusBadge";
import {
  BILLING_CYCLES,
  CURRENCIES,
  formatCurrency,
  formatCycleLabel,
  formatDateDisplay,
  getTodayIsoDate,
  PAYMENT_METHODS,
  SUBSCRIPTION_CATEGORIES,
} from "../utils/formatters";

export default function SubscriptionDiscoveryPage({ onSessionExpired, showToast }) {
  const [detections, setDetections] = useState([]);
  const [summary, setSummary] = useState({ pendingCount: 0, confirmedCount: 0, ignoredCount: 0 });
  const [gmailStatus, setGmailStatus] = useState(null);
  const [statusFilter, setStatusFilter] = useState("PENDING");
  const [searchQuery, setSearchQuery] = useState("");
  const [loading, setLoading] = useState(true);
  const [syncing, setSyncing] = useState(false);
  const [connectingGmail, setConnectingGmail] = useState(false);
  const [disconnecting, setDisconnecting] = useState(false);
  const [gmailError, setGmailError] = useState("");

  // Confirm modal
  const [confirmItem, setConfirmItem] = useState(null);
  const [confirmForm, setConfirmForm] = useState({});
  const [confirmError, setConfirmError] = useState("");
  const [confirmBusy, setConfirmBusy] = useState(false);

  // Edit modal
  const [editItem, setEditItem] = useState(null);
  const [editForm, setEditForm] = useState({});
  const [editBusy, setEditBusy] = useState(false);

  // Evidence modal
  const [evidenceItem, setEvidenceItem] = useState(null);

  const loadData = useCallback(async () => {
    setLoading(true);
    try {
      const [det, sum, gm] = await Promise.all([
        api.getDetections({
          status: statusFilter === "ALL" ? undefined : statusFilter,
          q: searchQuery.trim() || undefined,
        }),
        api.getDiscoverySummary(),
        api.getGmailStatus().catch(() => null),
      ]);
      setDetections(Array.isArray(det) ? det : []);
      if (sum) setSummary(sum);
      if (gm) setGmailStatus(gm);
    } catch (err) {
      if (err.status === 401) return onSessionExpired();
      showToast(err.message || "Failed to load subscription detections", "error");
    } finally {
      setLoading(false);
    }
  }, [statusFilter, searchQuery, onSessionExpired, showToast]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const handleSyncNow = async () => {
    setGmailError("");
    setSyncing(true);
    try {
      const res = await api.syncGmail();
      if (res.status === "SUCCESS") {
        showToast(
          `Sync finished: ${res.detectionsCreated} new detection(s), ${res.duplicatesSkipped} duplicate(s) skipped.`,
          "success"
        );
      } else {
        setGmailError(res.error || `Sync status: ${res.status}`);
        showToast(res.error || `Sync status: ${res.status}`, "error");
      }
      await loadData();
    } catch (err) {
      if (err.status === 401) return onSessionExpired();
      setGmailError(err.message || "Sync failed");
      showToast(err.message || "Sync failed", "error");
    } finally {
      setSyncing(false);
    }
  };

  const handleConnectGmail = async () => {
    setGmailError("");
    setConnectingGmail(true);
    try {
      const res = await api.getGmailConnectUrl();
      if (res?.authorizationUrl) {
        window.location.href = res.authorizationUrl;
      }
    } catch (err) {
      if (err.status === 401) return onSessionExpired();
      setGmailError(err.message || "Could not start Gmail authorization.");
      setConnectingGmail(false);
    }
  };

  const handleDisconnectGmail = async () => {
    setGmailError("");
    setDisconnecting(true);
    try {
      const res = await api.disconnectGmail(false);
      setGmailStatus(res);
      showToast("Gmail disconnected and stored tokens revoked.", "info");
    } catch (err) {
      if (err.status === 401) return onSessionExpired();
      setGmailError(err.message || "Could not disconnect Gmail.");
    } finally {
      setDisconnecting(false);
    }
  };

  const openConfirmModal = (item) => {
    setConfirmItem(item);
    setConfirmError("");
    setConfirmForm({
      merchantName: item.merchantName || "",
      amount: item.detectedAmount != null ? String(item.detectedAmount) : "",
      currency: item.currency || "INR",
      billingCycle: item.billingCycle || "MONTHLY",
      nextPaymentDate: item.nextPaymentDate || getTodayIsoDate(),
      paymentMethod: "Credit Card",
      category: "Other",
      forceCreate: false,
    });
  };

  const handleConfirm = async (e) => {
    e.preventDefault();
    setConfirmError("");
    setConfirmBusy(true);
    try {
      await api.confirmDetection(confirmItem.id, {
        ...confirmForm,
        amount: Number(confirmForm.amount),
      });
      showToast(`${confirmForm.merchantName} added to your tracked subscriptions!`, "success");
      setConfirmItem(null);
      await loadData();
    } catch (err) {
      if (err.status === 401) return onSessionExpired();
      setConfirmError(err.message || "Could not confirm detection.");
    } finally {
      setConfirmBusy(false);
    }
  };

  const openEditModal = (item) => {
    setEditItem(item);
    setEditForm({
      merchantName: item.merchantName || "",
      detectedAmount: item.detectedAmount != null ? String(item.detectedAmount) : "",
      currency: item.currency || "INR",
      billingCycle: item.billingCycle || "MONTHLY",
      nextPaymentDate: item.nextPaymentDate || "",
    });
  };

  const handleSaveEdit = async (e) => {
    e.preventDefault();
    setEditBusy(true);
    try {
      await api.updateDetection(editItem.id, {
        merchantName: editForm.merchantName,
        detectedAmount: editForm.detectedAmount ? Number(editForm.detectedAmount) : null,
        currency: editForm.currency,
        billingCycle: editForm.billingCycle,
        nextPaymentDate: editForm.nextPaymentDate || null,
      });
      showToast("Detection updated.", "success");
      setEditItem(null);
      await loadData();
    } catch (err) {
      if (err.status === 401) return onSessionExpired();
      showToast(err.message || "Could not update detection", "error");
    } finally {
      setEditBusy(false);
    }
  };

  const handleIgnore = async (item) => {
    try {
      await api.ignoreDetection(item.id);
      showToast(`Ignored detection for ${item.merchantName}.`, "info");
      await loadData();
    } catch (err) {
      if (err.status === 401) return onSessionExpired();
      showToast(err.message || "Could not ignore detection", "error");
    }
  };

  const openEvidence = async (item) => {
    try {
      const full = await api.getDetectionById(item.id);
      setEvidenceItem(full);
    } catch (err) {
      if (err.status === 401) return onSessionExpired();
      showToast(err.message || "Could not load evidence", "error");
    }
  };

  return (
    <div>
      <div className="page-header">
        <div>
          <div className="page-eyebrow">
            <Sparkles size={14} /> Gmail Review Inbox
          </div>
          <h1 className="page-title">Subscription Discovery</h1>
          <p className="page-subtitle">
            Review recurring payment signals detected from your connected Gmail. Nothing is added to your Subscriptions until you confirm it.
          </p>
        </div>
        <div className="header-actions">
          {gmailStatus?.connected ? (
            <button type="button" className="btn btn-primary btn-pill" onClick={handleSyncNow} disabled={syncing}>
              <RefreshCw size={15} className={syncing ? "spin-icon" : ""} />{" "}
              <span>{syncing ? "Syncing Gmail..." : "Sync Now"}</span>
            </button>
          ) : (
            <button
              type="button"
              className="btn btn-primary btn-pill"
              onClick={handleConnectGmail}
              disabled={connectingGmail || !gmailStatus?.configured}
            >
              <Mail size={15} /> {connectingGmail ? "Redirecting..." : "Connect Gmail"}
            </button>
          )}
        </div>
      </div>

      {/* Gmail Connection Panel */}
      <div className="card discovery-conn-card" style={{ marginBottom: "1.15rem", padding: "1.05rem 1.25rem" }}>
        <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", flexWrap: "wrap", gap: "0.75rem" }}>
          <div style={{ display: "flex", alignItems: "center", gap: "0.75rem", flexWrap: "wrap" }}>
            <span className="kpi-icon kpi-icon-teal"><Mail size={17} /></span>
            <div>
              <div style={{ display: "flex", alignItems: "center", gap: "0.5rem", flexWrap: "wrap" }}>
                <strong>Gmail Connection</strong>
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
              <div className="fs-xs text-secondary" style={{ marginTop: "0.15rem" }}>
                {gmailStatus?.connected
                  ? `${gmailStatus.googleEmail || "Connected account"} · Last sync: ${
                      gmailStatus.lastSuccessfulSyncAt ? formatDateDisplay(gmailStatus.lastSuccessfulSyncAt) : "Never"
                    } · Read-only scope (gmail.readonly)`
                  : gmailStatus?.configured
                  ? "Connect read-only Gmail access to automatically detect receipts, renewals, trials, and price changes."
                  : "Configure GOOGLE_CLIENT_ID, GOOGLE_CLIENT_SECRET & GOOGLE_TOKEN_ENCRYPTION_KEY to enable Gmail sync."}
              </div>
            </div>
          </div>
          <div className="action-row">
            <Link to="/settings?section=connected-accounts" className="btn btn-sm btn-ghost">
              Manage Connection
            </Link>
            {gmailStatus?.connected && (
              <button
                type="button"
                className="btn btn-sm btn-danger-soft"
                onClick={handleDisconnectGmail}
                disabled={disconnecting}
              >
                {disconnecting ? "Disconnecting..." : "Disconnect"}
              </button>
            )}
          </div>
        </div>
        {syncing && (
          <div className="sync-progress-track" role="status" aria-live="polite" style={{ marginTop: "0.8rem" }}>
            <div className="sync-progress-bar" />
          </div>
        )}
        {gmailError && (
          <div className="alert-banner alert-error" style={{ marginTop: "0.8rem", marginBottom: 0 }}>
            <AlertTriangle size={15} />
            <span>{gmailError}</span>
          </div>
        )}
      </div>

      {/* Summary Strip */}
      <div className="kpi-grid" style={{ marginBottom: "1.15rem" }}>
        <div className="kpi-card">
          <div className="kpi-label">Pending Review</div>
          <div className="kpi-value num">{summary.pendingCount ?? 0}</div>
          <div className="kpi-foot">Waiting for your confirmation</div>
        </div>
        <div className="kpi-card">
          <div className="kpi-label">Confirmed Subscriptions</div>
          <div className="kpi-value num">{summary.confirmedCount ?? 0}</div>
          <div className="kpi-foot">Added to your Autopays</div>
        </div>
        <div className="kpi-card">
          <div className="kpi-label">Ignored Signals</div>
          <div className="kpi-value num">{summary.ignoredCount ?? 0}</div>
          <div className="kpi-foot">Dismissed from review queue</div>
        </div>
      </div>

      {/* Filter Toolbar */}
      <div className="toolbar">
        <div className="tab-group">
          {[
            { key: "PENDING", label: "Pending Review" },
            { key: "CONFIRMED", label: "Confirmed" },
            { key: "IGNORED", label: "Ignored" },
            { key: "ALL", label: "All" },
          ].map((tab) => (
            <button
              key={tab.key}
              type="button"
              className={`tab-btn ${statusFilter === tab.key ? "tab-btn-active" : ""}`}
              onClick={() => setStatusFilter(tab.key)}
            >
              {tab.label}
            </button>
          ))}
        </div>
        <div className="search-box">
          <Search size={16} />
          <input
            type="text"
            placeholder="Search merchant or email subject..."
            value={searchQuery}
            onChange={(e) => setSearchQuery(e.target.value)}
          />
        </div>
      </div>

      <div className="card card-flush">
        {loading ? (
          <div className="card-loading"><div className="spinner" /><div>Loading detections...</div></div>
        ) : detections.length === 0 ? (
          <div className="empty-state">
            <div className="empty-icon"><Mail size={24} /></div>
            <h3>No Subscription Detections</h3>
            <p style={{ margin: "0 0 1rem", fontSize: "0.9rem" }}>
              {gmailStatus?.connected
                ? "Click Sync Gmail Now to scan recent receipts and renewal notifications."
                : "Connect your Gmail account in Settings (read-only) to discover subscriptions automatically."}
            </p>
            {!gmailStatus?.connected && (
              <Link to="/settings" className="btn btn-primary">Open Connected Accounts</Link>
            )}
          </div>
        ) : (
          <div className="table-wrap">
            <table className="data-table">
              <thead>
                <tr>
                  <th>Merchant &amp; Source</th>
                  <th>Amount</th>
                  <th>Frequency</th>
                  <th>Next / Evidence Date</th>
                  <th>Confidence</th>
                  <th>Status</th>
                  <th>Actions</th>
                </tr>
              </thead>
              <tbody>
                {detections.map((d) => {
                  const pct = Math.round(Number(d.confidenceScore || 0) * 100);
                  return (
                    <tr key={d.id} className="row-fade-in">
                      <td>
                        <div className="merchant-name">{d.merchantName}</div>
                        <div className="merchant-sub">{d.emailSubject || d.sender || "Gmail signal"}</div>
                        <div className="fs-xs text-secondary">{d.detectionType?.replace(/_/g, " ")}</div>
                      </td>
                      <td className="num fw-700">
                        {d.detectedAmount != null ? formatCurrency(d.detectedAmount, d.currency || "INR") : "—"}
                      </td>
                      <td>{d.billingCycle ? formatCycleLabel(d.billingCycle) : "Unknown"}</td>
                      <td>
                        <div>{d.nextPaymentDate ? formatDateDisplay(d.nextPaymentDate) : "—"}</div>
                        <div className="merchant-sub">Evidence: {formatDateDisplay(d.receivedDate)}</div>
                      </td>
                      <td>
                        <span className={`badge ${pct >= 75 ? "badge-success" : pct >= 50 ? "badge-warning" : "badge-neutral"} num`}>
                          {pct}%
                        </span>
                      </td>
                      <td>
                        <StatusBadge
                          status={
                            d.reviewStatus === "CONFIRMED"
                              ? "ACTIVE"
                              : d.reviewStatus === "IGNORED"
                              ? "DISMISSED"
                              : "PENDING"
                          }
                          label={d.reviewStatus}
                        />
                      </td>
                      <td>
                        <div className="action-row">
                          <button type="button" className="btn btn-sm btn-ghost" onClick={() => openEvidence(d)} title="View email evidence">
                            <Eye size={13} /> Evidence
                          </button>
                          {d.reviewStatus === "PENDING" && (
                            <>
                              <button type="button" className="btn btn-sm btn-success-soft" onClick={() => openConfirmModal(d)}>
                                <CheckCircle2 size={13} /> Confirm
                              </button>
                              <button type="button" className="btn btn-sm btn-secondary" onClick={() => openEditModal(d)}>
                                <Edit3 size={13} /> Edit
                              </button>
                              <button type="button" className="btn btn-sm btn-danger-soft" onClick={() => handleIgnore(d)}>
                                <XCircle size={13} /> Ignore
                              </button>
                            </>
                          )}
                          {d.confirmedAutopayId && (
                            <Link to={`/autopays/${d.confirmedAutopayId}`} className="btn btn-sm btn-secondary">
                              View Plan
                            </Link>
                          )}
                        </div>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}
      </div>

      {/* Confirm Detection Modal */}
      <Modal
        isOpen={Boolean(confirmItem)}
        onClose={() => setConfirmItem(null)}
        title={`Confirm Subscription — ${confirmItem?.merchantName || ""}`}
        subtitle="Verify extracted details before creating a tracked Autopay mandate."
      >
        {confirmError && (
          <div className="alert-banner alert-error"><AlertTriangle size={16} /><span>{confirmError}</span></div>
        )}
        <form onSubmit={handleConfirm}>
          <div className="form-grid" style={{ marginBottom: "0.85rem" }}>
            <div className="form-group">
              <label className="form-label">Merchant Name</label>
              <input className="form-input" value={confirmForm.merchantName || ""} onChange={(e) => setConfirmForm({ ...confirmForm, merchantName: e.target.value })} required />
            </div>
            <div className="form-group">
              <label className="form-label">Category</label>
              <select className="form-select" value={confirmForm.category || "Other"} onChange={(e) => setConfirmForm({ ...confirmForm, category: e.target.value })}>
                {SUBSCRIPTION_CATEGORIES.map((c) => <option key={c} value={c}>{c}</option>)}
              </select>
            </div>
          </div>
          <div className="form-grid" style={{ marginBottom: "0.85rem" }}>
            <div className="form-group">
              <label className="form-label">Amount</label>
              <input type="number" step="0.01" min="0.01" className="form-input" value={confirmForm.amount || ""} onChange={(e) => setConfirmForm({ ...confirmForm, amount: e.target.value })} required />
            </div>
            <div className="form-group">
              <label className="form-label">Currency</label>
              <select className="form-select" value={confirmForm.currency || "INR"} onChange={(e) => setConfirmForm({ ...confirmForm, currency: e.target.value })}>
                {CURRENCIES.map((c) => <option key={c} value={c}>{c}</option>)}
              </select>
            </div>
          </div>
          <div className="form-grid" style={{ marginBottom: "0.85rem" }}>
            <div className="form-group">
              <label className="form-label">Billing Cycle</label>
              <select className="form-select" value={confirmForm.billingCycle || "MONTHLY"} onChange={(e) => setConfirmForm({ ...confirmForm, billingCycle: e.target.value })}>
                {BILLING_CYCLES.map((c) => <option key={c} value={c}>{formatCycleLabel(c)}</option>)}
              </select>
            </div>
            <div className="form-group">
              <label className="form-label">Payment Method</label>
              <select className="form-select" value={confirmForm.paymentMethod || "Credit Card"} onChange={(e) => setConfirmForm({ ...confirmForm, paymentMethod: e.target.value })}>
                {PAYMENT_METHODS.map((m) => <option key={m} value={m}>{m}</option>)}
              </select>
            </div>
          </div>
          <div className="form-group" style={{ marginBottom: "0.85rem" }}>
            <label className="form-label">Next Payment Date</label>
            <input type="date" className="form-input" value={confirmForm.nextPaymentDate || ""} onChange={(e) => setConfirmForm({ ...confirmForm, nextPaymentDate: e.target.value })} required />
          </div>
          {confirmError && (
            <label className="fs-sm" style={{ display: "flex", alignItems: "center", gap: "0.45rem", marginBottom: "0.75rem" }}>
              <input type="checkbox" checked={Boolean(confirmForm.forceCreate)} onChange={(e) => setConfirmForm({ ...confirmForm, forceCreate: e.target.checked })} />
              Create anyway even if a similar subscription exists
            </label>
          )}
          <div className="modal-actions">
            <button type="button" className="btn btn-secondary" onClick={() => setConfirmItem(null)}>Cancel</button>
            <button type="submit" className="btn btn-primary" disabled={confirmBusy}>
              <Check size={15} /> {confirmBusy ? "Adding..." : "Confirm & Add Subscription"}
            </button>
          </div>
        </form>
      </Modal>

      {/* Edit Detection Modal */}
      <Modal
        isOpen={Boolean(editItem)}
        onClose={() => setEditItem(null)}
        title={`Edit Detection — ${editItem?.merchantName || ""}`}
        subtitle="Adjust extracted values before confirming."
      >
        <form onSubmit={handleSaveEdit}>
          <div className="form-group">
            <label className="form-label">Merchant Name</label>
            <input className="form-input" value={editForm.merchantName || ""} onChange={(e) => setEditForm({ ...editForm, merchantName: e.target.value })} required />
          </div>
          <div className="form-grid" style={{ marginBottom: "0.85rem" }}>
            <div className="form-group">
              <label className="form-label">Detected Amount</label>
              <input type="number" step="0.01" min="0.01" className="form-input" value={editForm.detectedAmount || ""} onChange={(e) => setEditForm({ ...editForm, detectedAmount: e.target.value })} />
            </div>
            <div className="form-group">
              <label className="form-label">Currency</label>
              <select className="form-select" value={editForm.currency || "INR"} onChange={(e) => setEditForm({ ...editForm, currency: e.target.value })}>
                {CURRENCIES.map((c) => <option key={c} value={c}>{c}</option>)}
              </select>
            </div>
          </div>
          <div className="form-grid">
            <div className="form-group">
              <label className="form-label">Billing Cycle</label>
              <select className="form-select" value={editForm.billingCycle || "MONTHLY"} onChange={(e) => setEditForm({ ...editForm, billingCycle: e.target.value })}>
                {BILLING_CYCLES.map((c) => <option key={c} value={c}>{formatCycleLabel(c)}</option>)}
              </select>
            </div>
            <div className="form-group">
              <label className="form-label">Next Payment Date</label>
              <input type="date" className="form-input" value={editForm.nextPaymentDate || ""} onChange={(e) => setEditForm({ ...editForm, nextPaymentDate: e.target.value })} />
            </div>
          </div>
          <div className="modal-actions">
            <button type="button" className="btn btn-secondary" onClick={() => setEditItem(null)}>Cancel</button>
            <button type="submit" className="btn btn-primary" disabled={editBusy}>Save Changes</button>
          </div>
        </form>
      </Modal>

      {/* Evidence Modal */}
      <Modal
        isOpen={Boolean(evidenceItem)}
        onClose={() => setEvidenceItem(null)}
        title={`Detection Evidence — ${evidenceItem?.merchantName || ""}`}
        subtitle={`Confidence ${Math.round(Number(evidenceItem?.confidenceScore || 0) * 100)}% · ${evidenceItem?.extractionStatus || ""}`}
      >
        {evidenceItem && (
          <div style={{ display: "grid", gap: "0.75rem" }}>
            <div className="fs-sm"><strong>Sender:</strong> {evidenceItem.sender || "—"}</div>
            <div className="fs-sm"><strong>Subject:</strong> {evidenceItem.emailSubject || "—"}</div>
            <div className="fs-sm"><strong>Received Date:</strong> {formatDateDisplay(evidenceItem.receivedDate)}</div>
            <div className="fs-sm"><strong>Source Message ID:</strong> <code className="fs-xs">{evidenceItem.sourceMessageId || "—"}</code></div>
            {(evidenceItem.evidence || []).map((ev) => (
              <div key={ev.id} style={{ padding: "0.85rem", borderRadius: "10px", border: "1px solid var(--border-color)", background: "var(--surface-subtle)" }}>
                <div className="fs-xs text-secondary fw-700" style={{ marginBottom: "0.3rem" }}>
                  {ev.evidenceType} · Rule: {ev.matchedRule}
                </div>
                <div className="fs-sm" style={{ lineHeight: 1.5 }}>{ev.extractedSnippet || "No snippet stored."}</div>
              </div>
            ))}
          </div>
        )}
      </Modal>
    </div>
  );
}
