import React, { useCallback, useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import { AlertTriangle, ArrowRightCircle, Check, Edit3, Plus, Timer, Trash2 } from "lucide-react";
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

const EMPTY_FORM = {
  merchantName: "",
  description: "",
  category: "Entertainment",
  trialStartDate: getTodayIsoDate(),
  trialExpiryDate: "",
  durationDays: "14",
  firstPaidAmount: "",
  currency: "INR",
  billingCycle: "MONTHLY",
  customIntervalDays: "",
  paymentMethod: "Credit Card",
  notes: "",
};

export default function FreeTrialsPage({ onSessionExpired, showToast, embedded = false }) {
  const navigate = useNavigate();
  const [trials, setTrials] = useState([]);
  const [loading, setLoading] = useState(true);
  const [statusFilter, setStatusFilter] = useState("ALL");
  const [modalOpen, setModalOpen] = useState(false);
  const [editing, setEditing] = useState(null);
  const [form, setForm] = useState(EMPTY_FORM);
  const [error, setError] = useState("");
  const [saving, setSaving] = useState(false);
  const [busyId, setBusyId] = useState(null);

  const load = useCallback(async () => {
    setLoading(true);
    try {
      const data = await api.getTrials(statusFilter === "ALL" ? undefined : statusFilter);
      setTrials(Array.isArray(data) ? data : []);
    } catch (err) {
      if (err.status === 401) return onSessionExpired();
      showToast(err.message || "Failed to load free trials", "error");
    } finally {
      setLoading(false);
    }
  }, [statusFilter, onSessionExpired, showToast]);

  useEffect(() => {
    load();
  }, [load]);

  const openNew = () => {
    setEditing(null);
    setForm(EMPTY_FORM);
    setError("");
    setModalOpen(true);
  };

  const openEdit = (t) => {
    setEditing(t);
    setForm({
      merchantName: t.merchantName || "",
      description: t.description || "",
      category: t.category || "Other",
      trialStartDate: t.trialStartDate || getTodayIsoDate(),
      trialExpiryDate: t.trialExpiryDate || "",
      durationDays: t.durationDays ? String(t.durationDays) : "",
      firstPaidAmount: String(t.firstPaidAmount || ""),
      currency: t.currency || "INR",
      billingCycle: t.billingCycle || "MONTHLY",
      customIntervalDays: t.customIntervalDays ? String(t.customIntervalDays) : "",
      paymentMethod: t.paymentMethod || "Credit Card",
      notes: t.notes || "",
    });
    setError("");
    setModalOpen(true);
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError("");
    const amt = Number(form.firstPaidAmount);
    if (!form.merchantName.trim() || Number.isNaN(amt) || amt <= 0) {
      setError("Merchant name and a positive first paid amount are required.");
      return;
    }
    if (!form.trialExpiryDate && (!form.durationDays || Number(form.durationDays) <= 0)) {
      setError("Provide either an expiry date or a positive duration in days.");
      return;
    }
    setSaving(true);
    try {
      const payload = {
        merchantName: form.merchantName.trim(),
        description: form.description.trim() || null,
        category: form.category,
        trialStartDate: form.trialStartDate,
        trialExpiryDate: form.trialExpiryDate || null,
        durationDays: form.trialExpiryDate ? null : Number(form.durationDays),
        firstPaidAmount: amt,
        currency: form.currency,
        billingCycle: form.billingCycle,
        customIntervalDays: form.billingCycle === "CUSTOM" ? Number(form.customIntervalDays || 30) : null,
        paymentMethod: form.paymentMethod,
        notes: form.notes.trim() || null,
      };
      if (editing) {
        await api.updateTrial(editing.id, payload);
        showToast("Free trial updated.", "success");
      } else {
        await api.createTrial(payload);
        showToast("Free trial added! Expiry reminders will run automatically.", "success");
      }
      setModalOpen(false);
      await load();
    } catch (err) {
      if (err.status === 401) return onSessionExpired();
      setError(err.message || "Failed to save trial.");
    } finally {
      setSaving(false);
    }
  };

  const handleConvert = async (t) => {
    setBusyId(t.id);
    try {
      const created = await api.convertTrial(t.id);
      showToast(`Converted ${t.merchantName} into a tracked subscription!`, "success");
      navigate(`/autopays/${created.id}`);
    } catch (err) {
      if (err.status === 401) return onSessionExpired();
      showToast(err.message || "Failed to convert trial", "error");
    } finally {
      setBusyId(null);
    }
  };

  const handleStatus = async (id, fn, msg) => {
    setBusyId(id);
    try {
      await fn();
      showToast(msg, "info");
      await load();
    } catch (err) {
      if (err.status === 401) return onSessionExpired();
      showToast(err.message || "Failed to update trial", "error");
    } finally {
      setBusyId(null);
    }
  };

  return (
    <div className="section-fade-in">
      {!embedded ? (
        <div className="page-header">
          <div>
            <div className="page-eyebrow">
              <Timer size={14} /> Trial Guard
            </div>
            <h1 className="page-title">Free Trials</h1>
            <p className="page-subtitle">
              Track free trials before the first paid charge hits, convert kept services, or record cancellations.
            </p>
          </div>
          <div className="header-actions">
            <button type="button" className="btn btn-primary btn-pill" onClick={openNew}>
              <Plus size={16} /> Add Free Trial
            </button>
          </div>
        </div>
      ) : (
        <div className="embedded-toolbar">
          <div className="fs-sm text-secondary">
            Track active trials and get notified before the first paid charge.
          </div>
          <button type="button" className="btn btn-primary btn-pill btn-sm" onClick={openNew}>
            <Plus size={15} /> Add Free Trial
          </button>
        </div>
      )}

      <div className="alert-banner alert-info" style={{ marginBottom: "1rem" }}>
        <span>
          <strong>Note:</strong> AutoPay-Manager tracks your trials and generates expiry reminders.
          Marking a trial as cancelled here records your status only — always cancel directly with the merchant to avoid charges.
        </span>
      </div>

      <div className="toolbar">
        <div className="tab-group">
          {["ALL", "ACTIVE", "EXPIRED", "CONVERTED", "CANCELLED"].map((st) => (
            <button
              key={st}
              type="button"
              className={`tab-btn ${statusFilter === st ? "tab-btn-active" : ""}`}
              onClick={() => setStatusFilter(st)}
            >
              {st === "ALL" ? "All Trials" : st}
            </button>
          ))}
        </div>
      </div>

      <div className="card card-flush">
        {loading ? (
          <div className="card-loading"><div className="spinner" /><div>Loading free trials...</div></div>
        ) : trials.length === 0 ? (
          <div className="empty-state">
            <div className="empty-icon"><Timer size={24} /></div>
            <h3>No Free Trials Tracked</h3>
            <p style={{ margin: "0 0 1rem", fontSize: "0.9rem" }}>
              Add your active trials so you get notified before the first paid billing date.
            </p>
            <button type="button" className="btn btn-primary" onClick={openNew}>
              <Plus size={15} /> Track First Trial
            </button>
          </div>
        ) : (
          <div className="table-wrap">
            <table className="data-table">
              <thead>
                <tr>
                  <th>Merchant</th>
                  <th>Trial Dates</th>
                  <th>First Charge</th>
                  <th>Cycle</th>
                  <th>Status</th>
                  <th>Actions</th>
                </tr>
              </thead>
              <tbody>
                {trials.map((t) => (
                  <tr key={t.id}>
                    <td>
                      <div className="merchant-name">{t.merchantName}</div>
                      <div className="merchant-sub">{t.category} · {t.paymentMethod}</div>
                    </td>
                    <td>
                      <div>Ends {formatDateDisplay(t.trialExpiryDate)}</div>
                      <div className="merchant-sub">
                        {t.status === "ACTIVE"
                          ? t.daysRemaining >= 0
                            ? `${t.daysRemaining} day(s) left`
                            : "Expired"
                          : `Started ${formatDateDisplay(t.trialStartDate)}`}
                      </div>
                    </td>
                    <td className="num fw-700">{formatCurrency(t.firstPaidAmount, t.currency)}</td>
                    <td>{formatCycleLabel(t.billingCycle, t.customIntervalDays)}</td>
                    <td>
                      <StatusBadge status={t.expiringSoon ? "WARNING" : t.status} label={t.expiringSoon ? "EXPIRING SOON" : t.status} />
                    </td>
                    <td>
                      <div className="action-row">
                        {(t.status === "ACTIVE" || t.status === "EXPIRED") && (
                          <button
                            type="button"
                            className="btn btn-sm btn-success-soft"
                            disabled={busyId === t.id}
                            onClick={() => handleConvert(t)}
                          >
                            <ArrowRightCircle size={13} /> Convert
                          </button>
                        )}
                        {t.status !== "CONVERTED" && (
                          <button type="button" className="btn btn-sm btn-secondary" onClick={() => openEdit(t)}>
                            <Edit3 size={13} /> Edit
                          </button>
                        )}
                        {t.status === "ACTIVE" && (
                          <button
                            type="button"
                            className="btn btn-sm btn-amber-soft"
                            disabled={busyId === t.id}
                            onClick={() => handleStatus(t.id, () => api.markTrialExpired(t.id), "Marked as expired.")}
                          >
                            Expire
                          </button>
                        )}
                        {(t.status === "ACTIVE" || t.status === "EXPIRED") && (
                          <button
                            type="button"
                            className="btn btn-sm btn-danger-soft"
                            disabled={busyId === t.id}
                            onClick={() => handleStatus(t.id, () => api.cancelTrial(t.id), "Trial marked cancelled (remember to cancel with merchant).")}
                          >
                            <Trash2 size={13} /> Cancel
                          </button>
                        )}
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>

      <Modal
        isOpen={modalOpen}
        onClose={() => setModalOpen(false)}
        title={editing ? `Edit Trial — ${editing.merchantName}` : "Add Free Trial"}
        subtitle="Leave expiry blank to compute automatically from start date + duration days."
      >
        {error && (
          <div className="alert-banner alert-error"><AlertTriangle size={16} /><span>{error}</span></div>
        )}
        <form onSubmit={handleSubmit}>
          <div className="form-grid" style={{ marginBottom: "0.85rem" }}>
            <div className="form-group">
              <label className="form-label">Merchant</label>
              <input className="form-input" value={form.merchantName} onChange={(e) => setForm({ ...form, merchantName: e.target.value })} required />
            </div>
            <div className="form-group">
              <label className="form-label">Category</label>
              <select className="form-select" value={form.category} onChange={(e) => setForm({ ...form, category: e.target.value })}>
                {SUBSCRIPTION_CATEGORIES.map((c) => <option key={c} value={c}>{c}</option>)}
              </select>
            </div>
          </div>

          <div className="form-grid" style={{ marginBottom: "0.85rem" }}>
            <div className="form-group">
              <label className="form-label">Trial Start Date</label>
              <input type="date" className="form-input" value={form.trialStartDate} onChange={(e) => setForm({ ...form, trialStartDate: e.target.value })} required />
            </div>
            <div className="form-group">
              <label className="form-label">Duration (days)</label>
              <input type="number" min="1" className="form-input" value={form.durationDays} onChange={(e) => setForm({ ...form, durationDays: e.target.value })} placeholder="e.g. 7, 14, 30" />
            </div>
          </div>

          <div className="form-group" style={{ marginBottom: "0.85rem" }}>
            <label className="form-label">Or Explicit Expiry Date (optional)</label>
            <input type="date" className="form-input" value={form.trialExpiryDate} onChange={(e) => setForm({ ...form, trialExpiryDate: e.target.value })} />
          </div>

          <div className="form-grid" style={{ marginBottom: "0.85rem" }}>
            <div className="form-group">
              <label className="form-label">First Paid Amount</label>
              <input type="number" step="0.01" min="0.01" className="form-input" value={form.firstPaidAmount} onChange={(e) => setForm({ ...form, firstPaidAmount: e.target.value })} required />
            </div>
            <div className="form-group">
              <label className="form-label">Currency</label>
              <select className="form-select" value={form.currency} onChange={(e) => setForm({ ...form, currency: e.target.value })}>
                {CURRENCIES.map((c) => <option key={c} value={c}>{c}</option>)}
              </select>
            </div>
          </div>

          <div className="form-grid" style={{ marginBottom: "0.85rem" }}>
            <div className="form-group">
              <label className="form-label">Billing Cycle</label>
              <select className="form-select" value={form.billingCycle} onChange={(e) => setForm({ ...form, billingCycle: e.target.value })}>
                {BILLING_CYCLES.map((c) => <option key={c} value={c}>{formatCycleLabel(c)}</option>)}
              </select>
            </div>
            <div className="form-group">
              <label className="form-label">Payment Method</label>
              <select className="form-select" value={form.paymentMethod} onChange={(e) => setForm({ ...form, paymentMethod: e.target.value })}>
                {PAYMENT_METHODS.map((m) => <option key={m} value={m}>{m}</option>)}
              </select>
            </div>
          </div>

          <div className="form-group">
            <label className="form-label">Notes</label>
            <input className="form-input" value={form.notes} onChange={(e) => setForm({ ...form, notes: e.target.value })} placeholder="Cancellation URL or reminder note" />
          </div>

          <div className="modal-actions">
            <button type="button" className="btn btn-secondary" onClick={() => setModalOpen(false)}>Close</button>
            <button type="submit" className="btn btn-primary" disabled={saving}>
              <Check size={15} /> {saving ? "Saving..." : editing ? "Save Changes" : "Save Trial"}
            </button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
