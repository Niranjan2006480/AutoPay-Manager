import React, { useCallback, useEffect, useMemo, useState } from "react";
import { Link } from "react-router-dom";
import {
  AlertTriangle,
  Check,
  CreditCard,
  Edit3,
  Eye,
  History,
  Pause,
  Play,
  PlusCircle,
  ReceiptIndianRupee,
  Search,
  Trash2,
} from "lucide-react";
import { api } from "../api/apiClient";
import Modal from "../components/Modal";
import PaymentMethodBadge from "../components/PaymentMethodBadge";
import StatusBadge from "../components/StatusBadge";
import {
  BILLING_CYCLES,
  CURRENCIES,
  formatCurrency,
  formatCycleLabel,
  formatDateDisplay,
  formatINR,
  generateTransactionReference,
  getTodayIsoDate,
  PAYMENT_METHODS,
  SUBSCRIPTION_CATEGORIES,
  toMonthlyEquivalent,
} from "../utils/formatters";

export default function AutopaysPage({ onSessionExpired, showToast }) {
  const [autopays, setAutopays] = useState([]);
  const [loading, setLoading] = useState(true);
  const [statusFilter, setStatusFilter] = useState("ALL");
  const [categoryFilter, setCategoryFilter] = useState("ALL");
  const [sortBy, setSortBy] = useState("nextPaymentDate");
  const [sortDir, setSortDir] = useState("asc");
  const [searchQuery, setSearchQuery] = useState("");
  const [busyId, setBusyId] = useState(null);

  // Edit modal state
  const [editingAutopay, setEditingAutopay] = useState(null);
  const [editForm, setEditForm] = useState({
    merchantName: "",
    description: "",
    category: "Other",
    amount: "",
    currency: "INR",
    billingCycle: "MONTHLY",
    customIntervalDays: "",
    nextPaymentDate: "",
    paymentMethod: "UPI",
    notes: "",
  });
  const [editError, setEditError] = useState("");
  const [savingEdit, setSavingEdit] = useState(false);

  // Cancel confirmation modal state
  const [cancellingAutopay, setCancellingAutopay] = useState(null);
  const [cancellingBusy, setCancellingBusy] = useState(false);

  // Record payment modal state
  const [payingAutopay, setPayingAutopay] = useState(null);
  const [payForm, setPayForm] = useState({
    amount: "",
    transactionDate: getTodayIsoDate(),
    transactionStatus: "SUCCESSFUL",
    transactionReference: "",
    description: "",
  });
  const [payError, setPayError] = useState("");
  const [savingPay, setSavingPay] = useState(false);

  const loadAutopays = useCallback(async () => {
    setLoading(true);
    try {
      const data = await api.getAutopays();
      setAutopays(Array.isArray(data) ? data : []);
    } catch (err) {
      if (err.status === 401) {
        onSessionExpired();
        return;
      }
      showToast(err.message || "Could not load autopays", "error");
    } finally {
      setLoading(false);
    }
  }, [onSessionExpired, showToast]);

  useEffect(() => {
    loadAutopays();
  }, [loadAutopays]);

  const counts = useMemo(
    () => ({
      ALL: autopays.length,
      ACTIVE: autopays.filter((a) => a.status === "ACTIVE").length,
      PAUSED: autopays.filter((a) => a.status === "PAUSED").length,
      CANCELLED: autopays.filter((a) => a.status === "CANCELLED").length,
    }),
    [autopays]
  );

  const filteredAutopays = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    const list = autopays.filter((ap) => {
      const matchesStatus = statusFilter === "ALL" || ap.status === statusFilter;
      const matchesCat =
        categoryFilter === "ALL" ||
        (ap.category || "Other").toLowerCase() === categoryFilter.toLowerCase();
      const matchesSearch =
        !q ||
        (ap.merchantName || "").toLowerCase().includes(q) ||
        (ap.paymentMethod || "").toLowerCase().includes(q) ||
        (ap.billingCycle || "").toLowerCase().includes(q) ||
        (ap.category || "").toLowerCase().includes(q);
      return matchesStatus && matchesCat && matchesSearch;
    });

    list.sort((a, b) => {
      let cmp = 0;
      if (sortBy === "amount") {
        cmp = Number(a.amount || 0) - Number(b.amount || 0);
      } else if (sortBy === "merchantName") {
        cmp = (a.merchantName || "").localeCompare(b.merchantName || "");
      } else {
        cmp = String(a.nextPaymentDate || "").localeCompare(String(b.nextPaymentDate || ""));
      }
      return sortDir === "desc" ? -cmp : cmp;
    });
    return list;
  }, [autopays, statusFilter, categoryFilter, searchQuery, sortBy, sortDir]);

  const activeMonthlyVisible = useMemo(() => {
    return filteredAutopays
      .filter((ap) => ap.status === "ACTIVE")
      .reduce(
        (sum, ap) => sum + toMonthlyEquivalent(ap.amount, ap.billingCycle, ap.customIntervalDays),
        0
      );
  }, [filteredAutopays]);

  const handlePause = async (ap) => {
    setBusyId(ap.id);
    try {
      await api.pauseAutopay(ap.id);
      showToast(`${ap.merchantName} paused and pending reminders suspended.`, "info");
      await loadAutopays();
    } catch (err) {
      if (err.status === 401) return onSessionExpired();
      showToast(err.message || "Failed to pause autopay", "error");
    } finally {
      setBusyId(null);
    }
  };

  const handleResume = async (ap) => {
    setBusyId(ap.id);
    try {
      await api.resumeAutopay(ap.id);
      showToast(`${ap.merchantName} resumed and fresh reminders generated.`, "success");
      await loadAutopays();
    } catch (err) {
      if (err.status === 401) return onSessionExpired();
      showToast(err.message || "Failed to resume autopay", "error");
    } finally {
      setBusyId(null);
    }
  };

  const openEditModal = (ap) => {
    setEditingAutopay(ap);
    setEditForm({
      merchantName: ap.merchantName || "",
      description: ap.description || "",
      category: ap.category || "Other",
      amount: ap.amount !== null && ap.amount !== undefined ? String(ap.amount) : "",
      currency: ap.currency || "INR",
      billingCycle: ap.billingCycle || "MONTHLY",
      customIntervalDays: ap.customIntervalDays ? String(ap.customIntervalDays) : "",
      nextPaymentDate: ap.nextPaymentDate || "",
      paymentMethod: ap.paymentMethod || "UPI",
      notes: ap.notes || "",
    });
    setEditError("");
  };

  const handleEditSubmit = async (e) => {
    e.preventDefault();
    setEditError("");

    const parsedAmount = Number(editForm.amount);
    if (!editForm.merchantName.trim()) {
      setEditError("Merchant name is required.");
      return;
    }
    if (Number.isNaN(parsedAmount) || parsedAmount <= 0) {
      setEditError("Amount must be greater than zero.");
      return;
    }
    if (!editForm.nextPaymentDate) {
      setEditError("Next payment date is required.");
      return;
    }
    if (editForm.billingCycle === "CUSTOM" && (!editForm.customIntervalDays || Number(editForm.customIntervalDays) < 1)) {
      setEditError("Custom billing interval must be at least 1 day.");
      return;
    }

    setSavingEdit(true);
    try {
      await api.updateAutopay(editingAutopay.id, {
        merchantName: editForm.merchantName.trim(),
        description: editForm.description.trim() || null,
        category: editForm.category,
        amount: parsedAmount,
        currency: editForm.currency,
        billingCycle: editForm.billingCycle,
        customIntervalDays: editForm.billingCycle === "CUSTOM" ? Number(editForm.customIntervalDays) : null,
        nextPaymentDate: editForm.nextPaymentDate,
        paymentMethod: editForm.paymentMethod.trim(),
        notes: editForm.notes.trim() || null,
      });
      showToast(`${editForm.merchantName.trim()} updated successfully.`, "success");
      setEditingAutopay(null);
      await loadAutopays();
    } catch (err) {
      if (err.status === 401) return onSessionExpired();
      setEditError(err.message || "Failed to update autopay.");
    } finally {
      setSavingEdit(false);
    }
  };

  const handleConfirmCancel = async () => {
    if (!cancellingAutopay) return;
    setCancellingBusy(true);
    try {
      await api.cancelAutopay(cancellingAutopay.id);
      showToast(`${cancellingAutopay.merchantName} permanently cancelled.`, "info");
      setCancellingAutopay(null);
      await loadAutopays();
    } catch (err) {
      if (err.status === 401) return onSessionExpired();
      showToast(err.message || "Failed to cancel autopay", "error");
    } finally {
      setCancellingBusy(false);
    }
  };

  const openPayModal = (ap) => {
    setPayingAutopay(ap);
    setPayForm({
      amount: ap.amount !== null && ap.amount !== undefined ? String(ap.amount) : "",
      transactionDate: getTodayIsoDate(),
      transactionStatus: "SUCCESSFUL",
      transactionReference: generateTransactionReference(),
      description: "",
    });
    setPayError("");
  };

  const handleRecordPayment = async (e) => {
    e.preventDefault();
    setPayError("");

    const parsedAmount = Number(payForm.amount);
    if (Number.isNaN(parsedAmount) || parsedAmount <= 0) {
      setPayError("Payment amount must be greater than zero.");
      return;
    }
    if (!payForm.transactionReference.trim()) {
      setPayError("Transaction reference is required.");
      return;
    }

    setSavingPay(true);
    try {
      await api.createTransaction({
        autopayId: payingAutopay.id,
        amount: parsedAmount,
        currency: payingAutopay.currency || "INR",
        paymentMethod: payingAutopay.paymentMethod,
        transactionDate: payForm.transactionDate || getTodayIsoDate(),
        transactionStatus: payForm.transactionStatus,
        transactionReference: payForm.transactionReference.trim(),
        description: payForm.description.trim() || null,
        manualEntry: true,
      });
      showToast(
        payForm.transactionStatus === "SUCCESSFUL"
          ? `Payment recorded! Last payment date updated for ${payingAutopay.merchantName}.`
          : `Transaction recorded with status ${payForm.transactionStatus}.`,
        "success"
      );
      setPayingAutopay(null);
      await loadAutopays();
    } catch (err) {
      if (err.status === 401) return onSessionExpired();
      setPayError(err.message || "Failed to record payment transaction.");
    } finally {
      setSavingPay(false);
    }
  };

  const methodOptionsForEdit = PAYMENT_METHODS.includes(editForm.paymentMethod)
    ? PAYMENT_METHODS
    : [editForm.paymentMethod, ...PAYMENT_METHODS].filter(Boolean);

  return (
    <div>
      <div className="page-header">
        <div>
          <div className="page-eyebrow">Mandates Portfolio</div>
          <h1 className="page-title">My Autopays</h1>
          <p className="page-subtitle">
            Manage subscription lifecycle states, filter by category, track price changes, and record payments.
          </p>
        </div>
        <div className="header-actions">
          <div className="summary-pill">
            <span>Active monthly shown:</span>
            <strong className="num">{formatINR(activeMonthlyVisible)}/mo</strong>
          </div>
          <Link to="/autopays/new" className="btn btn-primary btn-pill">
            <PlusCircle size={16} />
            <span>Add Autopay</span>
          </Link>
        </div>
      </div>

      {/* Filter Tabs + Category + Sort + Search */}
      <div className="toolbar" style={{ flexWrap: "wrap", gap: "0.75rem" }}>
        <div className="tab-group">
          {["ALL", "ACTIVE", "PAUSED", "CANCELLED"].map((tab) => (
            <button
              key={tab}
              type="button"
              className={`tab-btn ${statusFilter === tab ? "tab-btn-active" : ""}`}
              onClick={() => setStatusFilter(tab)}
            >
              <span>{tab === "ALL" ? "All Mandates" : tab}</span>
              <span className="tab-count num">{counts[tab]}</span>
            </button>
          ))}
        </div>

        <div style={{ display: "flex", gap: "0.5rem", flexWrap: "wrap", alignItems: "center" }}>
          <select
            className="form-select"
            style={{ width: "auto", padding: "0.42rem 0.65rem" }}
            value={categoryFilter}
            onChange={(e) => setCategoryFilter(e.target.value)}
            aria-label="Filter by category"
          >
            <option value="ALL">All Categories</option>
            {SUBSCRIPTION_CATEGORIES.map((c) => (
              <option key={c} value={c}>{c}</option>
            ))}
          </select>

          <select
            className="form-select"
            style={{ width: "auto", padding: "0.42rem 0.65rem" }}
            value={`${sortBy}:${sortDir}`}
            onChange={(e) => {
              const [field, dir] = e.target.value.split(":");
              setSortBy(field);
              setSortDir(dir);
            }}
            aria-label="Sort subscriptions"
          >
            <option value="nextPaymentDate:asc">Next Due (Soonest)</option>
            <option value="nextPaymentDate:desc">Next Due (Latest)</option>
            <option value="amount:desc">Amount (High → Low)</option>
            <option value="amount:asc">Amount (Low → High)</option>
            <option value="merchantName:asc">Merchant (A → Z)</option>
          </select>

          <div className="search-box">
            <Search size={16} />
            <input
              type="text"
              placeholder="Search merchant or category..."
              value={searchQuery}
              onChange={(e) => setSearchQuery(e.target.value)}
            />
          </div>
        </div>
      </div>

      <div className="card card-flush">
        {loading ? (
          <div className="card-loading">
            <div className="spinner" />
            <div>Loading mandates...</div>
          </div>
        ) : filteredAutopays.length === 0 ? (
          <div className="empty-state">
            <div className="empty-icon">
              <CreditCard size={24} />
            </div>
            <h3>No Mandates Found</h3>
            <p style={{ margin: "0 0 1.1rem", fontSize: "0.9rem" }}>
              {autopays.length === 0
                ? "Create your first recurring subscription or utility mandate to start tracking debits."
                : "No mandates match your current search or filters."}
            </p>
            {autopays.length === 0 && (
              <Link to="/autopays/new" className="btn btn-primary">
                <PlusCircle size={16} />
                <span>Add Your First Autopay</span>
              </Link>
            )}
          </div>
        ) : (
          <div className="table-wrap">
            <table className="data-table">
              <thead>
                <tr>
                  <th>Merchant</th>
                  <th>Amount</th>
                  <th>Cycle</th>
                  <th>Schedule</th>
                  <th>Payment Mode</th>
                  <th>Status</th>
                  <th>Actions</th>
                </tr>
              </thead>
              <tbody>
                {filteredAutopays.map((ap) => {
                  const monthlyEq = toMonthlyEquivalent(ap.amount, ap.billingCycle, ap.customIntervalDays);
                  const isBusy = busyId === ap.id;
                  return (
                    <tr key={ap.id}>
                      <td>
                        <div className="merchant-cell">
                          <div className="merchant-avatar">
                            {(ap.merchantName || "A")[0].toUpperCase()}
                          </div>
                          <div>
                            <Link
                              to={`/autopays/${ap.id}`}
                              className="merchant-name"
                              style={{ color: "inherit", textDecoration: "none" }}
                            >
                              {ap.merchantName}
                            </Link>
                            <div className="merchant-sub">
                              {ap.category || "Other"}
                              {ap.lastPaymentDate
                                ? ` • Paid ${formatDateDisplay(ap.lastPaymentDate)}`
                                : " • No payment logged"}
                            </div>
                          </div>
                        </div>
                      </td>
                      <td>
                        <div className="num fw-700">
                          {formatCurrency(ap.amount, ap.currency)}
                        </div>
                        {ap.billingCycle !== "MONTHLY" && (
                          <div className="merchant-sub num">
                            ≈ {formatCurrency(monthlyEq, ap.currency)}/mo
                          </div>
                        )}
                      </td>
                      <td>{formatCycleLabel(ap.billingCycle, ap.customIntervalDays)}</td>
                      <td>
                        <div>{formatDateDisplay(ap.nextPaymentDate)}</div>
                        <div className="merchant-sub">
                          {ap.overdue ? "Overdue!" : "Next due date"}
                        </div>
                      </td>
                      <td>
                        <PaymentMethodBadge method={ap.paymentMethod} />
                      </td>
                      <td>
                        <StatusBadge status={ap.overdue ? "OVERDUE" : ap.status} />
                      </td>
                      <td>
                        <div className="action-row">
                          <Link
                            to={`/autopays/${ap.id}`}
                            className="btn btn-sm btn-ghost"
                            title="View details & price history"
                          >
                            <Eye size={13} />
                            <span>Details</span>
                          </Link>
                          {ap.status === "ACTIVE" && (
                            <button
                              type="button"
                              className="btn btn-sm btn-amber-soft"
                              onClick={() => handlePause(ap)}
                              disabled={isBusy}
                            >
                              <Pause size={13} />
                              <span>Pause</span>
                            </button>
                          )}
                          {ap.status === "PAUSED" && (
                            <button
                              type="button"
                              className="btn btn-sm btn-success-soft"
                              onClick={() => handleResume(ap)}
                              disabled={isBusy}
                            >
                              <Play size={13} />
                              <span>Resume</span>
                            </button>
                          )}
                          {ap.status !== "CANCELLED" && (
                            <>
                              <button
                                type="button"
                                className="btn btn-sm btn-secondary"
                                onClick={() => openEditModal(ap)}
                                disabled={isBusy}
                              >
                                <Edit3 size={13} />
                                <span>Edit</span>
                              </button>
                              <button
                                type="button"
                                className="btn btn-sm btn-indigo-soft"
                                onClick={() => openPayModal(ap)}
                                disabled={isBusy}
                              >
                                <ReceiptIndianRupee size={13} />
                                <span>Pay</span>
                              </button>
                            </>
                          )}
                          <Link
                            to={`/transactions?autopayId=${ap.id}`}
                            className="btn btn-sm btn-ghost"
                            title="View payment history"
                          >
                            <History size={13} />
                            <span>Ledger</span>
                          </Link>
                          {ap.status !== "CANCELLED" && (
                            <button
                              type="button"
                              className="btn btn-sm btn-danger-soft"
                              onClick={() => setCancellingAutopay(ap)}
                              disabled={isBusy}
                            >
                              <Trash2 size={13} />
                              <span>Cancel</span>
                            </button>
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

      {/* Edit Autopay Modal */}
      <Modal
        isOpen={Boolean(editingAutopay)}
        onClose={() => setEditingAutopay(null)}
        title={`Edit Mandate — ${editingAutopay?.merchantName || ""}`}
        subtitle="Changing amount automatically records a price history entry. Changing the date regenerates reminders."
      >
        {editError && (
          <div className="alert-banner alert-error">
            <AlertTriangle size={17} />
            <span>{editError}</span>
          </div>
        )}
        <form onSubmit={handleEditSubmit}>
          <div className="form-grid" style={{ marginBottom: "0.9rem" }}>
            <div className="form-group">
              <label className="form-label">Merchant Name</label>
              <input
                type="text"
                className="form-input"
                value={editForm.merchantName}
                onChange={(e) => setEditForm({ ...editForm, merchantName: e.target.value })}
                required
              />
            </div>
            <div className="form-group">
              <label className="form-label">Category</label>
              <select
                className="form-select"
                value={editForm.category}
                onChange={(e) => setEditForm({ ...editForm, category: e.target.value })}
              >
                {SUBSCRIPTION_CATEGORIES.map((c) => <option key={c} value={c}>{c}</option>)}
              </select>
            </div>
          </div>

          <div className="form-grid" style={{ marginBottom: "0.9rem" }}>
            <div className="form-group">
              <label className="form-label">Amount</label>
              <input
                type="number"
                step="0.01"
                min="0.01"
                className="form-input"
                value={editForm.amount}
                onChange={(e) => setEditForm({ ...editForm, amount: e.target.value })}
                required
              />
            </div>
            <div className="form-group">
              <label className="form-label">Currency</label>
              <select
                className="form-select"
                value={editForm.currency}
                onChange={(e) => setEditForm({ ...editForm, currency: e.target.value })}
              >
                {CURRENCIES.map((c) => <option key={c} value={c}>{c}</option>)}
              </select>
            </div>
          </div>

          <div className="form-grid" style={{ marginBottom: "0.9rem" }}>
            <div className="form-group">
              <label className="form-label">Billing Cycle</label>
              <select
                className="form-select"
                value={editForm.billingCycle}
                onChange={(e) => setEditForm({ ...editForm, billingCycle: e.target.value })}
              >
                {BILLING_CYCLES.map((cycle) => (
                  <option key={cycle} value={cycle}>{formatCycleLabel(cycle)}</option>
                ))}
              </select>
            </div>
            <div className="form-group">
              <label className="form-label">Payment Method</label>
              <select
                className="form-select"
                value={editForm.paymentMethod}
                onChange={(e) => setEditForm({ ...editForm, paymentMethod: e.target.value })}
              >
                {methodOptionsForEdit.map((mode) => (
                  <option key={mode} value={mode}>{mode}</option>
                ))}
              </select>
            </div>
          </div>

          {editForm.billingCycle === "CUSTOM" && (
            <div className="form-group" style={{ marginBottom: "0.9rem" }}>
              <label className="form-label">Custom Interval (Days)</label>
              <input
                type="number"
                min="1"
                max="3650"
                className="form-input"
                value={editForm.customIntervalDays}
                onChange={(e) => setEditForm({ ...editForm, customIntervalDays: e.target.value })}
                required
              />
            </div>
          )}

          <div className="form-group" style={{ marginBottom: "0.9rem" }}>
            <label className="form-label">Next Payment Date</label>
            <input
              type="date"
              className="form-input"
              value={editForm.nextPaymentDate}
              onChange={(e) => setEditForm({ ...editForm, nextPaymentDate: e.target.value })}
              required
            />
          </div>

          <div className="form-group">
            <label className="form-label">Notes</label>
            <input
              type="text"
              className="form-input"
              value={editForm.notes}
              onChange={(e) => setEditForm({ ...editForm, notes: e.target.value })}
            />
          </div>

          <div className="modal-actions">
            <button type="button" className="btn btn-secondary" onClick={() => setEditingAutopay(null)}>
              Close
            </button>
            <button type="submit" className="btn btn-primary" disabled={savingEdit}>
              <Check size={16} />
              <span>{savingEdit ? "Saving..." : "Save Changes"}</span>
            </button>
          </div>
        </form>
      </Modal>

      {/* Permanent Cancel Confirmation Modal */}
      <Modal
        isOpen={Boolean(cancellingAutopay)}
        onClose={() => setCancellingAutopay(null)}
        title="Cancel Autopay Mandate Permanently?"
        subtitle={cancellingAutopay?.merchantName}
        width="460px"
      >
        <p className="text-secondary fs-md" style={{ margin: "0 0 1rem", lineHeight: 1.55 }}>
          Are you sure you want to cancel <strong>{cancellingAutopay?.merchantName}</strong> (
          <strong className="num">{formatCurrency(cancellingAutopay?.amount, cancellingAutopay?.currency)}</strong>)?
        </p>
        <div className="alert-banner alert-info" style={{ marginBottom: 0 }}>
          <AlertTriangle size={18} style={{ flexShrink: 0 }} />
          <span>
            Cancellation is permanent: cancelled mandates cannot be resumed, all pending
            reminders are cancelled, and existing transaction history is preserved.
          </span>
        </div>
        <div className="modal-actions">
          <button type="button" className="btn btn-secondary" onClick={() => setCancellingAutopay(null)}>
            Keep Mandate
          </button>
          <button type="button" className="btn btn-danger" onClick={handleConfirmCancel} disabled={cancellingBusy}>
            <Trash2 size={15} />
            <span>{cancellingBusy ? "Cancelling..." : "Yes, Cancel Permanently"}</span>
          </button>
        </div>
      </Modal>

      {/* Record Payment Shortcut Modal */}
      <Modal
        isOpen={Boolean(payingAutopay)}
        onClose={() => setPayingAutopay(null)}
        title={`Record Payment — ${payingAutopay?.merchantName || ""}`}
        subtitle="Logs a manual transaction entry and preserves nextPaymentDate."
      >
        {payError && (
          <div className="alert-banner alert-error">
            <AlertTriangle size={17} />
            <span>{payError}</span>
          </div>
        )}
        <form onSubmit={handleRecordPayment}>
          <div className="form-grid" style={{ marginBottom: "0.9rem" }}>
            <div className="form-group">
              <label className="form-label">Amount</label>
              <input
                type="number"
                step="0.01"
                min="0.01"
                className="form-input"
                value={payForm.amount}
                onChange={(e) => setPayForm({ ...payForm, amount: e.target.value })}
                required
              />
            </div>
            <div className="form-group">
              <label className="form-label">Transaction Date</label>
              <input
                type="date"
                className="form-input"
                value={payForm.transactionDate}
                onChange={(e) => setPayForm({ ...payForm, transactionDate: e.target.value })}
                required
              />
            </div>
          </div>

          <div className="form-grid" style={{ marginBottom: "0.9rem" }}>
            <div className="form-group">
              <label className="form-label">Status</label>
              <select
                className="form-select"
                value={payForm.transactionStatus}
                onChange={(e) => setPayForm({ ...payForm, transactionStatus: e.target.value })}
              >
                <option value="SUCCESSFUL">SUCCESSFUL</option>
                <option value="PENDING">PENDING</option>
                <option value="FAILED">FAILED</option>
                <option value="REFUNDED">REFUNDED</option>
              </select>
            </div>
            <div className="form-group">
              <label className="form-label">Reference ID</label>
              <input
                type="text"
                className="form-input mono"
                value={payForm.transactionReference}
                onChange={(e) => setPayForm({ ...payForm, transactionReference: e.target.value })}
                required
              />
            </div>
          </div>

          <div className="form-group">
            <label className="form-label">Description (Optional)</label>
            <input
              type="text"
              className="form-input"
              value={payForm.description}
              onChange={(e) => setPayForm({ ...payForm, description: e.target.value })}
              placeholder="e.g. Monthly auto-debit confirmed on statement"
            />
          </div>

          <div className="alert-banner alert-info" style={{ marginBottom: 0 }}>
            <span>
              When status is <strong>SUCCESSFUL</strong>, only{" "}
              <code>lastPaymentDate</code> updates—<code>nextPaymentDate</code> stays unchanged.
            </span>
          </div>

          <div className="modal-actions">
            <button type="button" className="btn btn-secondary" onClick={() => setPayingAutopay(null)}>
              Cancel
            </button>
            <button type="submit" className="btn btn-primary" disabled={savingPay}>
              <ReceiptIndianRupee size={16} />
              <span>{savingPay ? "Recording..." : "Save Payment"}</span>
            </button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
