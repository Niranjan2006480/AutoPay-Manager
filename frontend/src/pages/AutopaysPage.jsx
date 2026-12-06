import React, { useCallback, useEffect, useMemo, useState } from "react";
import { Link } from "react-router-dom";
import {
  AlertTriangle,
  Check,
  CreditCard,
  Edit3,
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
  formatCycleLabel,
  formatDateDisplay,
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

  const counts = useMemo(() => {
    return {
      ALL: autopays.length,
      ACTIVE: autopays.filter((a) => a.status === "ACTIVE").length,
      PAUSED: autopays.filter((a) => a.status === "PAUSED").length,
      CANCELLED: autopays.filter((a) => a.status === "CANCELLED").length,
    };
  }, [autopays]);

  const filteredAutopays = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    return autopays.filter((ap) => {
      const matchesStatus = statusFilter === "ALL" || ap.status === statusFilter;
      const matchesSearch =
        !q ||
        ap.merchantName.toLowerCase().includes(q) ||
        ap.paymentMethod.toLowerCase().includes(q) ||
        ap.billingCycle.toLowerCase().includes(q);
      return matchesStatus && matchesSearch;
    });
  }, [autopays, statusFilter, searchQuery]);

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
          <h1 className="page-title">My Autopays</h1>
          <p className="page-subtitle">
            Manage mandate lifecycle states, edit terms, record ₹ payments, and track monthly equivalents.
          </p>
        </div>
        <div className="header-actions">
          <div className="card" style={{ padding: "0.45rem 0.9rem", borderRadius: "999px" }}>
            <span style={{ fontSize: "0.78rem", color: "#6c7386", marginRight: "0.4rem" }}>
              Active monthly shown:
            </span>
            <strong className="num">{formatINR(activeMonthlyVisible)}/mo</strong>
          </div>
          <Link to="/autopays/new" className="btn btn-primary">
            <PlusCircle size={16} />
            <span>Add Autopay</span>
          </Link>
        </div>
      </div>

      {/* Filter Tabs + Search */}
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

        <div className="search-box">
          <Search size={16} color="#555B6E" />
          <input
            type="text"
            placeholder="Search merchant or payment mode..."
            value={searchQuery}
            onChange={(e) => setSearchQuery(e.target.value)}
          />
        </div>
      </div>

      <div className="card" style={{ padding: 0, overflow: "hidden" }}>
        {loading ? (
          <div style={{ padding: "3rem", textAlign: "center" }}>
            <div className="spinner" style={{ margin: "0 auto 0.75rem" }} />
            <div>Loading mandates...</div>
          </div>
        ) : filteredAutopays.length === 0 ? (
          <div className="empty-state">
            <div className="empty-icon">
              <CreditCard size={24} />
            </div>
            <h3 style={{ margin: "0 0 0.35rem", color: "#3d4354" }}>No Mandates Found</h3>
            <p style={{ margin: "0 0 1.1rem", fontSize: "0.9rem" }}>
              {autopays.length === 0
                ? "Create your first recurring subscription or utility mandate to start tracking ₹ debits."
                : "No mandates match your current search or status filter."}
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
                  return (
                    <tr key={ap.id}>
                      <td>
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
                      <td>
                        <div className="num" style={{ fontWeight: 700 }}>
                          {formatINR(ap.amount)}
                        </div>
                        {ap.billingCycle !== "MONTHLY" && (
                          <div className="merchant-sub num">≈ {formatINR(monthlyEq)}/mo</div>
                        )}
                      </td>
                      <td>{formatCycleLabel(ap.billingCycle)}</td>
                      <td>
                        <div>{formatDateDisplay(ap.nextPaymentDate)}</div>
                        <div className="merchant-sub">Next due date</div>
                      </td>
                      <td>
                        <PaymentMethodBadge method={ap.paymentMethod} />
                      </td>
                      <td>
                        <StatusBadge status={ap.status} />
                      </td>
                      <td>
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
        subtitle="Changing the next payment date automatically regenerates pending reminders."
      >
        {editError && (
          <div className="alert-banner alert-error">
            <AlertTriangle size={17} />
            <span>{editError}</span>
          </div>
        )}
        <form onSubmit={handleEditSubmit}>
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

          <div className="form-grid" style={{ marginBottom: "0.9rem" }}>
            <div className="form-group">
              <label className="form-label">Amount (₹)</label>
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
              <label className="form-label">Billing Cycle</label>
              <select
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
              <label className="form-label">Payment Method</label>
              <select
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
              <label className="form-label">Next Payment Date</label>
              <input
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
        <p style={{ margin: "0 0 1rem", color: "#555B6E", lineHeight: 1.55, fontSize: "0.92rem" }}>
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
        subtitle="Logs a transaction in payment_transactions and preserves nextPaymentDate."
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
              <label className="form-label">Amount (₹)</label>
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

          <div className="alert-banner alert-info" style={{ marginBottom: 0 }}>
            <span>
              When status is <strong>SUCCESSFUL</strong>, only{" "}
              <code>lastPaymentDate</code> updates—<code>nextPaymentDate</code> stays unchanged.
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
