import React, { useCallback, useEffect, useMemo, useState } from "react";
import { Link, useSearchParams } from "react-router-dom";
import {
  AlertTriangle,
  CheckCircle2,
  Clock,
  Info,
  Plus,
  ReceiptIndianRupee,
  RefreshCw,
  Search,
  XCircle,
} from "lucide-react";
import { api } from "../api/apiClient";
import Modal from "../components/Modal";
import StatusBadge from "../components/StatusBadge";
import {
  formatDateDisplay,
  formatINR,
  generateTransactionReference,
  getTodayIsoDate,
} from "../utils/formatters";

export default function TransactionsPage({ onSessionExpired, showToast }) {
  const [searchParams, setSearchParams] = useSearchParams();
  const initialAutopayFilter = searchParams.get("autopayId") || "ALL";

  const [transactions, setTransactions] = useState([]);
  const [autopays, setAutopays] = useState([]);
  const [loading, setLoading] = useState(true);
  const [statusFilter, setStatusFilter] = useState("ALL");
  const [selectedAutopayId, setSelectedAutopayId] = useState(initialAutopayFilter);
  const [searchQuery, setSearchQuery] = useState("");

  // Record Payment Modal state
  const [modalOpen, setModalOpen] = useState(false);
  const [form, setForm] = useState({
    autopayId: "",
    amount: "",
    transactionDate: getTodayIsoDate(),
    transactionStatus: "SUCCESSFUL",
    transactionReference: generateTransactionReference(),
  });
  const [formError, setFormError] = useState("");
  const [fieldErrors, setFieldErrors] = useState({});
  const [submitting, setSubmitting] = useState(false);

  const loadData = useCallback(async () => {
    setLoading(true);
    try {
      const [autopayList, txList] = await Promise.all([
        api.getAutopays(),
        selectedAutopayId !== "ALL"
          ? api.getTransactionsByAutopay(selectedAutopayId)
          : api.getAllTransactions(),
      ]);
      setAutopays(autopayList || []);
      setTransactions(txList || []);
    } catch (err) {
      if (err.status === 401) {
        onSessionExpired();
        return;
      }
      showToast(err.message || "Failed to load transactions", "error");
    } finally {
      setLoading(false);
    }
  }, [onSessionExpired, selectedAutopayId, showToast]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const handleAutopayFilterChange = (val) => {
    setSelectedAutopayId(val);
    if (val === "ALL") {
      searchParams.delete("autopayId");
      setSearchParams(searchParams, { replace: true });
    } else {
      setSearchParams({ autopayId: val }, { replace: true });
    }
  };

  const counts = useMemo(
    () => ({
      ALL: transactions.length,
      SUCCESSFUL: transactions.filter((t) => t.transactionStatus === "SUCCESSFUL").length,
      PENDING: transactions.filter((t) => t.transactionStatus === "PENDING").length,
      FAILED: transactions.filter((t) => t.transactionStatus === "FAILED").length,
    }),
    [transactions]
  );

  const successfulTotal = useMemo(() => {
    return transactions
      .filter((t) => t.transactionStatus === "SUCCESSFUL")
      .reduce((sum, t) => sum + Number(t.amount || 0), 0);
  }, [transactions]);

  const filteredTransactions = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    return transactions.filter((tx) => {
      const matchesStatus =
        statusFilter === "ALL" || tx.transactionStatus === statusFilter;
      const matchesSearch =
        !q ||
        (tx.merchantName || "").toLowerCase().includes(q) ||
        (tx.transactionReference || "").toLowerCase().includes(q);
      return matchesStatus && matchesSearch;
    });
  }, [transactions, statusFilter, searchQuery]);

  const openRecordModal = () => {
    const defaultAutopay =
      selectedAutopayId !== "ALL"
        ? autopays.find((a) => String(a.id) === String(selectedAutopayId))
        : autopays[0];

    setForm({
      autopayId: defaultAutopay ? String(defaultAutopay.id) : "",
      amount: defaultAutopay ? String(defaultAutopay.amount) : "",
      transactionDate: getTodayIsoDate(),
      transactionStatus: "SUCCESSFUL",
      transactionReference: generateTransactionReference(),
    });
    setFormError("");
    setFieldErrors({});
    setModalOpen(true);
  };

  const handleAutopaySelection = (autopayIdStr) => {
    const chosen = autopays.find((a) => String(a.id) === autopayIdStr);
    setForm((prev) => ({
      ...prev,
      autopayId: autopayIdStr,
      amount: chosen ? String(chosen.amount) : prev.amount,
    }));
  };

  const handleSubmitTransaction = async (e) => {
    e.preventDefault();
    setFormError("");
    setFieldErrors({});

    if (!form.autopayId) {
      setFieldErrors({ autopayId: "Please select an autopay mandate" });
      return;
    }
    const parsedAmount = Number(form.amount);
    if (Number.isNaN(parsedAmount) || parsedAmount <= 0) {
      setFieldErrors({ amount: "Amount must be greater than ₹0.00" });
      return;
    }
    if (!form.transactionReference.trim()) {
      setFieldErrors({ transactionReference: "Transaction reference is required" });
      return;
    }

    setSubmitting(true);
    try {
      await api.createTransaction({
        autopayId: Number(form.autopayId),
        amount: parsedAmount,
        transactionDate: form.transactionDate || getTodayIsoDate(),
        transactionStatus: form.transactionStatus,
        transactionReference: form.transactionReference.trim(),
      });
      showToast(
        form.transactionStatus === "SUCCESSFUL"
          ? "Payment recorded! Mandate lastPaymentDate updated cleanly."
          : `Transaction logged with status ${form.transactionStatus}.`,
        "success"
      );
      setModalOpen(false);
      await loadData();
    } catch (err) {
      if (err.status === 401) return onSessionExpired();
      setFormError(err.message || "Failed to record payment transaction.");
      if (err.validationErrors) {
        setFieldErrors(err.validationErrors);
      }
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div>
      <div className="page-header">
        <div>
          <h1 className="page-title">Payment Transaction Ledger</h1>
          <p className="page-subtitle">
            Complete ₹ debit ledger across your mandates, plus manual payment logging.
          </p>
        </div>
        <div className="header-actions">
          <button
            type="button"
            className="btn btn-primary"
            onClick={openRecordModal}
            disabled={autopays.length === 0}
          >
            <Plus size={16} />
            <span>Record Payment</span>
          </button>
        </div>
      </div>

      {/* Ledger Summary Cards */}
      <div className="kpi-grid">
        <div className="kpi-card kpi-card-hero">
          <div className="kpi-hero-rupee">
            <CheckCircle2 size={28} />
          </div>
          <div>
            <div className="kpi-label">Successful Payments Volume</div>
            <div className="kpi-value num">{formatINR(successfulTotal)}</div>
            <div className="kpi-foot">{counts.SUCCESSFUL} settled transaction(s) in current view</div>
          </div>
        </div>

        <div className="kpi-card">
          <div className="kpi-top">
            <span className="kpi-label">Pending Settlement</span>
            <span className="kpi-icon kpi-icon-peach">
              <Clock size={18} />
            </span>
          </div>
          <div className="kpi-value num">{counts.PENDING}</div>
          <div className="kpi-foot">Awaiting confirmation without changing lastPaymentDate</div>
        </div>

        <div className="kpi-card">
          <div className="kpi-top">
            <span className="kpi-label">Failed Attempts</span>
            <span className="kpi-icon kpi-icon-slate">
              <XCircle size={18} />
            </span>
          </div>
          <div className="kpi-value num">{counts.FAILED}</div>
          <div className="kpi-foot">Preserved for audit &amp; reconciliation</div>
        </div>
      </div>

      {/* Filter Bar */}
      <div className="toolbar">
        <div className="tab-group">
          {["ALL", "SUCCESSFUL", "PENDING", "FAILED"].map((tab) => (
            <button
              key={tab}
              type="button"
              className={`tab-btn ${statusFilter === tab ? "tab-btn-active" : ""}`}
              onClick={() => setStatusFilter(tab)}
            >
              <span>{tab === "ALL" ? "All Entries" : tab}</span>
              <span className="tab-count num">{counts[tab]}</span>
            </button>
          ))}
        </div>

        <div style={{ display: "flex", gap: "0.65rem", flexWrap: "wrap", alignItems: "center" }}>
          <select
            className="form-select"
            style={{ width: "auto", minWidth: "200px", padding: "0.46rem 0.75rem" }}
            value={selectedAutopayId}
            onChange={(e) => handleAutopayFilterChange(e.target.value)}
            aria-label="Filter by mandate"
          >
            <option value="ALL">All Autopay Mandates</option>
            {autopays.map((ap) => (
              <option key={ap.id} value={String(ap.id)}>
                {ap.merchantName} ({formatINR(ap.amount)})
              </option>
            ))}
          </select>

          <div className="search-box">
            <Search size={16} color="#555B6E" />
            <input
              type="text"
              placeholder="Search reference or merchant..."
              value={searchQuery}
              onChange={(e) => setSearchQuery(e.target.value)}
            />
          </div>
        </div>
      </div>

      {/* Transactions Table */}
      <div className="card" style={{ padding: 0, overflow: "hidden" }}>
        {loading ? (
          <div style={{ padding: "3rem", textAlign: "center" }}>
            <div className="spinner" style={{ margin: "0 auto 0.75rem" }} />
            <div>Loading payment history...</div>
          </div>
        ) : filteredTransactions.length === 0 ? (
          <div className="empty-state">
            <div className="empty-icon">
              <ReceiptIndianRupee size={24} />
            </div>
            <h3 style={{ margin: "0 0 0.35rem", color: "#3d4354" }}>No Payment Transactions Yet</h3>
            <p style={{ margin: "0 0 1.1rem", fontSize: "0.9rem" }}>
              {autopays.length === 0
                ? "Add an autopay mandate first before recording payment transactions."
                : "Record a payment on any mandate to build your verifiable ₹ debit history."}
            </p>
            {autopays.length === 0 ? (
              <Link to="/autopays/new" className="btn btn-primary">
                Create Mandate First
              </Link>
            ) : (
              <button type="button" className="btn btn-primary" onClick={openRecordModal}>
                <Plus size={16} />
                <span>Record First Payment</span>
              </button>
            )}
          </div>
        ) : (
          <div className="table-wrap">
            <table className="data-table">
              <thead>
                <tr>
                  <th>Reference ID</th>
                  <th>Merchant Mandate</th>
                  <th>Amount (₹)</th>
                  <th>Transaction Date</th>
                  <th>Status</th>
                </tr>
              </thead>
              <tbody>
                {filteredTransactions.map((tx) => (
                  <tr key={tx.id}>
                    <td className="mono" style={{ fontWeight: 600, fontSize: "0.83rem" }}>
                      {tx.transactionReference}
                    </td>
                    <td>
                      <div className="merchant-name">{tx.merchantName}</div>
                      <div className="merchant-sub">Mandate #{tx.autopayId}</div>
                    </td>
                    <td className="num" style={{ fontWeight: 700 }}>
                      {formatINR(tx.amount)}
                    </td>
                    <td>{formatDateDisplay(tx.transactionDate)}</td>
                    <td>
                      <StatusBadge status={tx.transactionStatus} />
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>

      {/* Record Payment Modal */}
      <Modal
        isOpen={modalOpen}
        onClose={() => setModalOpen(false)}
        title="Record Payment Transaction"
        subtitle="Creates a transaction row in MySQL linked to your selected autopay mandate."
      >
        {formError && (
          <div className="alert-banner alert-error">
            <AlertTriangle size={17} />
            <span>{formError}</span>
          </div>
        )}

        <form onSubmit={handleSubmitTransaction} noValidate>
          <div className="form-group">
            <label className="form-label" htmlFor="tx-autopay">
              Autopay Mandate
            </label>
            <select
              id="tx-autopay"
              className="form-select"
              value={form.autopayId}
              onChange={(e) => handleAutopaySelection(e.target.value)}
              required
            >
              <option value="">Select a mandate</option>
              {autopays.map((ap) => (
                <option key={ap.id} value={String(ap.id)}>
                  {ap.merchantName} — {formatINR(ap.amount)} ({ap.status})
                </option>
              ))}
            </select>
            {fieldErrors.autopayId && (
              <span className="field-error">{fieldErrors.autopayId}</span>
            )}
          </div>

          <div className="form-grid" style={{ marginBottom: "0.9rem" }}>
            <div className="form-group">
              <label className="form-label" htmlFor="tx-amount">
                Paid Amount (₹)
              </label>
              <input
                id="tx-amount"
                type="number"
                step="0.01"
                min="0.01"
                className="form-input"
                value={form.amount}
                onChange={(e) => setForm({ ...form, amount: e.target.value })}
                required
              />
              {fieldErrors.amount && <span className="field-error">{fieldErrors.amount}</span>}
            </div>

            <div className="form-group">
              <label className="form-label" htmlFor="tx-date">
                Transaction Date
              </label>
              <input
                id="tx-date"
                type="date"
                className="form-input"
                value={form.transactionDate}
                onChange={(e) => setForm({ ...form, transactionDate: e.target.value })}
                required
              />
            </div>
          </div>

          <div className="form-grid" style={{ marginBottom: "0.9rem" }}>
            <div className="form-group">
              <label className="form-label" htmlFor="tx-status">
                Payment Status
              </label>
              <select
                id="tx-status"
                className="form-select"
                value={form.transactionStatus}
                onChange={(e) => setForm({ ...form, transactionStatus: e.target.value })}
              >
                <option value="SUCCESSFUL">SUCCESSFUL</option>
                <option value="PENDING">PENDING</option>
                <option value="FAILED">FAILED</option>
              </select>
            </div>

            <div className="form-group">
              <label className="form-label" htmlFor="tx-ref">
                Transaction Reference
              </label>
              <div style={{ display: "flex", gap: "0.4rem" }}>
                <input
                  id="tx-ref"
                  type="text"
                  className="form-input mono"
                  value={form.transactionReference}
                  onChange={(e) => setForm({ ...form, transactionReference: e.target.value })}
                  required
                />
                <button
                  type="button"
                  className="icon-btn"
                  title="Generate new reference"
                  onClick={() =>
                    setForm((prev) => ({
                      ...prev,
                      transactionReference: generateTransactionReference(),
                    }))
                  }
                >
                  <RefreshCw size={15} />
                </button>
              </div>
              {fieldErrors.transactionReference && (
                <span className="field-error">{fieldErrors.transactionReference}</span>
              )}
            </div>
          </div>

          <div className="alert-banner alert-info" style={{ marginBottom: 0 }}>
            <Info size={17} style={{ flexShrink: 0, marginTop: "1px" }} />
            <span>
              <strong>Rule:</strong> Recording a <strong>SUCCESSFUL</strong> payment updates{" "}
              <code>lastPaymentDate</code> on the mandate only. <code>nextPaymentDate</code> stays
              unchanged.
            </span>
          </div>

          <div className="modal-actions">
            <button
              type="button"
              className="btn btn-secondary"
              onClick={() => setModalOpen(false)}
            >
              Cancel
            </button>
            <button type="submit" className="btn btn-primary" disabled={submitting}>
              <ReceiptIndianRupee size={16} />
              <span>{submitting ? "Recording..." : "Confirm & Record Payment"}</span>
            </button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
