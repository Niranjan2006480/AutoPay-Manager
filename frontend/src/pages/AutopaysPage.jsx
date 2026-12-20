import React, { useCallback, useEffect, useMemo, useState } from "react";
import { Link } from "react-router-dom";
import {
  AlertTriangle,
  Check,
  CreditCard,
  Edit3,
  History,
  Info,
  Pause,
  Play,
  PlusCircle,
  ReceiptIndianRupee,
  RefreshCw,
  Search,
  Trash2,
} from "lucide-react";
import { api } from "../api/apiClient";
import EmptyState from "../components/EmptyState";
import Modal from "../components/Modal";
import PaymentMethodBadge from "../components/PaymentMethodBadge";
import StatusBadge from "../components/StatusBadge";
import {
  formatCycleLabel,
  formatDateDisplay,
  formatDueBadge,
  formatINR,
  generateTransactionReference,
  getTodayIsoDate,
  toMonthlyEquivalent,
} from "../utils/formatters";

const PAYMENT_METHODS = ["UPI", "Credit Card", "Debit Card", "Bank Account", "Other"];
const BILLING_CYCLES = ["WEEKLY", "MONTHLY", "QUARTERLY", "YEARLY"];

export default function AutopaysPage({ onSessionExpired, showToast }) {
  const [autopays, setAutopays] = useState([]);
  const [loading, setLoading] = useState(true);
  const [statusFilter, setStatusFilter] = useState("ALL");
  const [methodFilter, setMethodFilter] = useState("ALL");
  const [sortBy, setSortBy] = useState("NEXT_DATE");
  const [searchQuery, setSearchQuery] = useState("");
  const [busyId, setBusyId] = useState(null);

  // Edit modal state
  const [editingAutopay, setEditingAutopay] = useState(null);
  const [editForm, setEditForm] = useState({
    merchantName: "",
    amount: "",
    billingCycle: "MONTHLY",
    nextPaymentDate: "",
    paymentMethod: "UPI",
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
  });
  const [payError, setPayError] = useState("");
  const [savingPay, setSavingPay] = useState(false);

  const loadAutopays = useCallback(async () => {
    setLoading(true);
    try {
      const data = await api.getAutopays();
      setAutopays(data || []);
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

  const availableMethods = useMemo(() => {
    const unique = new Set(autopays.map((a) => a.paymentMethod).filter(Boolean));
    return Array.from(unique);
  }, [autopays]);

  const filteredAutopays = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    const list = autopays.filter((ap) => {
      const matchesStatus = statusFilter === "ALL" || ap.status === statusFilter;
      const matchesMethod = methodFilter === "ALL" || ap.paymentMethod === methodFilter;
      const matchesSearch =
        !q ||
        (ap.merchantName || "").toLowerCase().includes(q) ||
        (ap.paymentMethod || "").toLowerCase().includes(q) ||
        (ap.billingCycle || "").toLowerCase().includes(q);
      return matchesStatus && matchesMethod && matchesSearch;
    });

    return [...list].sort((a, b) => {
      if (sortBy === "AMOUNT_DESC") {
        return Number(b.amount || 0) - Number(a.amount || 0);
      }
      if (sortBy === "MERCHANT_ASC") {
        return String(a.merchantName || "").localeCompare(String(b.merchantName || ""));
      }
      return String(a.nextPaymentDate || "").localeCompare(String(b.nextPaymentDate || ""));
    });
  }, [autopays, statusFilter, methodFilter, searchQuery, sortBy]);

  const activeMonthlyVisible = useMemo(() => {
    return filteredAutopays
      .filter((ap) => ap.status === "ACTIVE")
      .reduce((sum, ap) => sum + toMonthlyEquivalent(ap.amount, ap.billingCycle), 0);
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
      amount: ap.amount !== null && ap.amount !== undefined ? String(ap.amount) : "",
      billingCycle: ap.billingCycle || "MONTHLY",
      nextPaymentDate: ap.nextPaymentDate || "",
      paymentMethod: ap.paymentMethod || "UPI",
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
      setEditError("Amount must be greater than ₹0.00.");
      return;
    }
    if (!editForm.nextPaymentDate) {
      setEditError("Next payment date is required.");
      return;
    }

    setSavingEdit(true);
    try {
      await api.updateAutopay(editingAutopay.id, {
        merchantName: editForm.merchantName.trim(),
        amount: parsedAmount,
        billingCycle: editForm.billingCycle,
        nextPaymentDate: editForm.nextPaymentDate,
        paymentMethod: editForm.paymentMethod.trim(),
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
    });
    setPayError("");
  };

  const handleRecordPayment = async (e) => {
    e.preventDefault();
    setPayError("");

    const parsedAmount = Number(payForm.amount);
    if (Number.isNaN(parsedAmount) || parsedAmount <= 0) {
      setPayError("Payment amount must be greater than ₹0.00.");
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
        transactionDate: payForm.transactionDate || getTodayIsoDate(),
        transactionStatus: payForm.transactionStatus,
        transactionReference: payForm.transactionReference.trim(),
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
            Manage recurring mandate states, edit terms, record ₹ payments, and monitor monthly impact.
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

      {/* Filter Tabs + Method/Sort + Search */}
      <div className="toolbar">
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

<<<<<<< HEAD
        <div className="search-box">
          <Search size={16} />
          <input
            type="text"
            placeholder="Search merchant or payment mode..."
            value={searchQuery}
            onChange={(e) => setSearchQuery(e.target.value)}
          />
=======
        <div className="toolbar-controls">
          {availableMethods.length > 0 && (
            <select
              className="form-select"
              style={{ width: "auto", minWidth: "150px", padding: "0.48rem 0.75rem" }}
              value={methodFilter}
              onChange={(e) => setMethodFilter(e.target.value)}
              aria-label="Filter by payment method"
            >
              <option value="ALL">All Methods</option>
              {availableMethods.map((method) => (
                <option key={method} value={method}>
                  {method}
                </option>
              ))}
            </select>
          )}

          <select
            className="form-select"
            style={{ width: "auto", minWidth: "160px", padding: "0.48rem 0.75rem" }}
            value={sortBy}
            onChange={(e) => setSortBy(e.target.value)}
            aria-label="Sort mandates"
          >
            <option value="NEXT_DATE">Sort: Next Due Date</option>
            <option value="AMOUNT_DESC">Sort: Highest Amount</option>
            <option value="MERCHANT_ASC">Sort: Merchant (A–Z)</option>
          </select>

          <div className="search-box">
            <Search size={16} color="#64748B" />
            <input
              type="text"
              placeholder="Search merchant or channel..."
              value={searchQuery}
              onChange={(e) => setSearchQuery(e.target.value)}
            />
          </div>
>>>>>>> 32c9b694860aa3acaa5af55e240ea7cdcc8fe806
        </div>
      </div>

      <div className="card card-flush">
        {loading ? (
<<<<<<< HEAD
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
=======
          <div className="loading-card">
            <div className="spinner" style={{ margin: "0 auto 0.75rem" }} />
            <div>Loading mandates...</div>
          </div>
        ) : filteredAutopays.length === 0 ? (
          <EmptyState
            icon={CreditCard}
            title="No Mandates Found"
            description={
              autopays.length === 0
>>>>>>> 32c9b694860aa3acaa5af55e240ea7cdcc8fe806
                ? "Create your first recurring subscription or utility mandate to start tracking ₹ debits."
                : "No mandates match your current search, status, or payment channel filter."
            }
            action={
              autopays.length === 0 ? (
                <Link to="/autopays/new" className="btn btn-primary">
                  <PlusCircle size={16} />
                  <span>Add Your First Autopay</span>
                </Link>
              ) : (
                <button
                  type="button"
                  className="btn btn-secondary"
                  onClick={() => {
                    setStatusFilter("ALL");
                    setMethodFilter("ALL");
                    setSearchQuery("");
                  }}
                >
                  Clear Filters
                </button>
              )
            }
          />
        ) : (
          <div className="table-wrap">
            <table className="data-table responsive-table">
              <thead>
                <tr>
                  <th>Merchant</th>
                  <th>Amount (₹)</th>
                  <th>Cycle</th>
                  <th>Schedule</th>
                  <th>Payment Mode</th>
                  <th>Status</th>
                  <th>Actions</th>
                </tr>
              </thead>
              <tbody>
                {filteredAutopays.map((ap) => {
                  const monthlyEq = toMonthlyEquivalent(ap.amount, ap.billingCycle);
                  const isBusy = busyId === ap.id;
                  const dueInfo =
                    ap.status === "ACTIVE" ? formatDueBadge(ap.nextPaymentDate) : null;

                  return (
                    <tr key={ap.id}>
                      <td className="td-primary">
                        <div className="merchant-cell">
                          <div className="merchant-avatar">
                            {(ap.merchantName || "A")[0].toUpperCase()}
                          </div>
                          <div>
                            <div className="merchant-name">{ap.merchantName}</div>
                            <div className="merchant-sub">
                              ID #{ap.id}
                              {ap.lastPaymentDate
                                ? ` • Paid ${formatDateDisplay(ap.lastPaymentDate)}`
                                : " • No payment logged"}
                            </div>
                          </div>
                        </div>
                      </td>
                      <td data-label="Amount">
                        <div className="num" style={{ fontWeight: 700 }}>
                          {formatINR(ap.amount)}
                        </div>
                        {ap.billingCycle !== "MONTHLY" && (
                          <div className="merchant-sub num">≈ {formatINR(monthlyEq)}/mo</div>
                        )}
                      </td>
                      <td data-label="Cycle">{formatCycleLabel(ap.billingCycle)}</td>
                      <td data-label="Next Due">
                        <div style={{ fontWeight: 500 }}>
                          {formatDateDisplay(ap.nextPaymentDate)}
                        </div>
                        {dueInfo && (
                          <span
                            className={`badge badge-${dueInfo.tone}`}
                            style={{ marginTop: "0.2rem" }}
                          >
                            {dueInfo.label}
                          </span>
                        )}
                      </td>
                      <td data-label="Channel">
                        <PaymentMethodBadge method={ap.paymentMethod} />
                      </td>
                      <td data-label="Status">
                        <StatusBadge status={ap.status} />
                      </td>
                      <td className="td-actions">
                        <div className="action-row">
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
        subtitle="Updating the next payment date automatically refreshes pending reminders."
      >
        {editError && (
          <div className="alert-banner alert-error">
            <AlertTriangle size={17} />
            <span>{editError}</span>
          </div>
        )}
        <form onSubmit={handleEditSubmit}>
          <div className="form-group">
            <label className="form-label" htmlFor="edit-merchant">
              Merchant Name
            </label>
            <input
              id="edit-merchant"
              type="text"
              className="form-input"
              value={editForm.merchantName}
              onChange={(e) => setEditForm({ ...editForm, merchantName: e.target.value })}
              required
            />
          </div>

          <div className="form-grid" style={{ marginBottom: "0.95rem" }}>
            <div className="form-group">
              <label className="form-label" htmlFor="edit-amount">
                Amount (₹)
              </label>
              <input
                id="edit-amount"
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
              <label className="form-label" htmlFor="edit-cycle">
                Billing Cycle
              </label>
              <select
                id="edit-cycle"
                className="form-select"
                value={editForm.billingCycle}
                onChange={(e) => setEditForm({ ...editForm, billingCycle: e.target.value })}
              >
                {BILLING_CYCLES.map((cycle) => (
                  <option key={cycle} value={cycle}>
                    {formatCycleLabel(cycle)}
                  </option>
                ))}
              </select>
            </div>
          </div>

          <div className="form-grid">
            <div className="form-group">
              <label className="form-label" htmlFor="edit-method">
                Payment Method
              </label>
              <select
                id="edit-method"
                className="form-select"
                value={editForm.paymentMethod}
                onChange={(e) => setEditForm({ ...editForm, paymentMethod: e.target.value })}
              >
                {methodOptionsForEdit.map((mode) => (
                  <option key={mode} value={mode}>
                    {mode}
                  </option>
                ))}
              </select>
            </div>
            <div className="form-group">
              <label className="form-label" htmlFor="edit-date">
                Next Payment Date
              </label>
              <input
                id="edit-date"
                type="date"
                className="form-input"
                value={editForm.nextPaymentDate}
                onChange={(e) => setEditForm({ ...editForm, nextPaymentDate: e.target.value })}
                required
              />
            </div>
          </div>

          <div className="modal-actions">
            <button
              type="button"
              className="btn btn-secondary"
              onClick={() => setEditingAutopay(null)}
            >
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
<<<<<<< HEAD
        <p className="text-secondary fs-md" style={{ margin: "0 0 1rem", lineHeight: 1.55 }}>
=======
        <p style={{ margin: "0 0 1rem", color: "var(--text-secondary)", lineHeight: 1.55, fontSize: "0.91rem" }}>
>>>>>>> 32c9b694860aa3acaa5af55e240ea7cdcc8fe806
          Are you sure you want to cancel <strong>{cancellingAutopay?.merchantName}</strong> (
          <strong className="num">{formatINR(cancellingAutopay?.amount)}</strong>)?
        </p>
        <div className="alert-banner alert-info" style={{ marginBottom: 0 }}>
          <AlertTriangle size={18} style={{ flexShrink: 0 }} />
          <span>
            Cancellation is permanent: cancelled mandates cannot be resumed, all pending
            reminders are cancelled, and existing transaction history is preserved.
          </span>
        </div>
        <div className="modal-actions">
          <button
            type="button"
            className="btn btn-secondary"
            onClick={() => setCancellingAutopay(null)}
          >
            Keep Mandate
          </button>
          <button
            type="button"
            className="btn btn-danger"
            onClick={handleConfirmCancel}
            disabled={cancellingBusy}
          >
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
        subtitle="Record a completed, pending, or failed payment against this mandate."
      >
        {payError && (
          <div className="alert-banner alert-error">
            <AlertTriangle size={17} />
            <span>{payError}</span>
          </div>
        )}
        <form onSubmit={handleRecordPayment}>
          <div className="form-grid" style={{ marginBottom: "0.95rem" }}>
            <div className="form-group">
              <label className="form-label" htmlFor="quick-pay-amount">
                Amount (₹)
              </label>
              <input
                id="quick-pay-amount"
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
              <label className="form-label" htmlFor="quick-pay-date">
                Transaction Date
              </label>
              <input
                id="quick-pay-date"
                type="date"
                className="form-input"
                value={payForm.transactionDate}
                onChange={(e) => setPayForm({ ...payForm, transactionDate: e.target.value })}
                required
              />
            </div>
          </div>

          <div className="form-grid" style={{ marginBottom: "0.95rem" }}>
            <div className="form-group">
              <label className="form-label" htmlFor="quick-pay-status">
                Status
              </label>
              <select
                id="quick-pay-status"
                className="form-select"
                value={payForm.transactionStatus}
                onChange={(e) => setPayForm({ ...payForm, transactionStatus: e.target.value })}
              >
                <option value="SUCCESSFUL">SUCCESSFUL</option>
                <option value="PENDING">PENDING</option>
                <option value="FAILED">FAILED</option>
              </select>
            </div>
            <div className="form-group">
              <label className="form-label" htmlFor="quick-pay-ref">
                Reference ID
              </label>
              <div style={{ display: "flex", gap: "0.4rem" }}>
                <input
                  id="quick-pay-ref"
                  type="text"
                  className="form-input mono"
                  value={payForm.transactionReference}
                  onChange={(e) =>
                    setPayForm({ ...payForm, transactionReference: e.target.value })
                  }
                  required
                />
                <button
                  type="button"
                  className="icon-btn"
                  title="Generate new reference"
                  onClick={() =>
                    setPayForm((prev) => ({
                      ...prev,
                      transactionReference: generateTransactionReference(),
                    }))
                  }
                >
                  <RefreshCw size={15} />
                </button>
              </div>
            </div>
          </div>

          <div className="alert-banner alert-info" style={{ marginBottom: 0 }}>
            <Info size={17} style={{ flexShrink: 0, marginTop: "1px" }} />
            <span>
              When status is <strong>SUCCESSFUL</strong>, the mandate&apos;s last payment date
              updates while the scheduled <span>nextPaymentDate</span> stays unchanged.
            </span>
          </div>

          <div className="modal-actions">
            <button
              type="button"
              className="btn btn-secondary"
              onClick={() => setPayingAutopay(null)}
            >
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
