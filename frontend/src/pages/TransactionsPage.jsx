import React, { useCallback, useEffect, useMemo, useState } from "react";
import { Link, useSearchParams } from "react-router-dom";
import {
  AlertTriangle,
  CheckCircle2,
  Clock,
  Download,
  Info,
  Plus,
  ReceiptIndianRupee,
  RefreshCw,
  Search,
  XCircle,
} from "lucide-react";
import { api } from "../api/apiClient";
import EmptyState from "../components/EmptyState";
import Modal from "../components/Modal";
import StatusBadge from "../components/StatusBadge";
import {
  exportTransactionsCsv,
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

  const volumeByStatus = useMemo(() => {
    return transactions.reduce(
      (acc, t) => {
        const amt = Number(t.amount || 0);
        if (t.transactionStatus === "SUCCESSFUL") acc.successful += amt;
        if (t.transactionStatus === "PENDING") acc.pending += amt;
        if (t.transactionStatus === "FAILED") acc.failed += amt;
        return acc;
      },
      { successful: 0, pending: 0, failed: 0 }
    );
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
          ? "Payment recorded and mandate last payment date updated."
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
          <div className="page-eyebrow">Debit History</div>
          <h1 className="page-title">Payment Transaction Ledger</h1>
          <p className="page-subtitle">
            Complete ₹ debit ledger across your mandates, with manual settlement recording and CSV export.
          </p>
        </div>
        <div className="header-actions">
          <button
            type="button"
<<<<<<< HEAD
            className="btn btn-primary btn-pill"
=======
            className="btn btn-secondary"
            onClick={() => exportTransactionsCsv(filteredTransactions)}
            disabled={filteredTransactions.length === 0}
          >
            <Download size={15} />
            <span>Export CSV</span>
          </button>
          <button
            type="button"
            className="btn btn-primary"
>>>>>>> 32c9b694860aa3acaa5af55e240ea7cdcc8fe806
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
<<<<<<< HEAD
          <div className="kpi-hero-rupee">
            <CheckCircle2 size={28} />
          </div>
          <div className="kpi-hero-body">
            <div className="kpi-label">Successful Payments Volume</div>
            <div className="kpi-value num">{formatINR(successfulTotal)}</div>
            <div className="kpi-foot">{counts.SUCCESSFUL} settled transaction(s) in current view</div>
=======
          <div className="kpi-top">
            <span className="kpi-label">Successful Payments Volume</span>
            <span className="kpi-icon">
              <CheckCircle2 size={18} />
            </span>
>>>>>>> 32c9b694860aa3acaa5af55e240ea7cdcc8fe806
          </div>
          <div className="kpi-value num">{formatINR(volumeByStatus.successful)}</div>
          <div className="kpi-foot">{counts.SUCCESSFUL} settled transaction(s) in current view</div>
        </div>

        <div className="kpi-card">
          <div className="kpi-top">
            <span className="kpi-label">Pending Settlement</span>
            <span className="kpi-icon kpi-icon-peach">
              <Clock size={18} />
            </span>
          </div>
          <div className="kpi-value num">{counts.PENDING}</div>
          <div className="kpi-foot num">
            {volumeByStatus.pending > 0
              ? `${formatINR(volumeByStatus.pending)} awaiting confirmation`
              : "No pending settlements in current view"}
          </div>
        </div>

        <div className="kpi-card">
          <div className="kpi-top">
            <span className="kpi-label">Failed Attempts</span>
            <span className="kpi-icon kpi-icon-danger">
              <XCircle size={18} />
            </span>
          </div>
          <div className="kpi-value num">{counts.FAILED}</div>
          <div className="kpi-foot num">
            {volumeByStatus.failed > 0
              ? `${formatINR(volumeByStatus.failed)} logged for reconciliation`
              : "No failed payment attempts recorded"}
          </div>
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

        <div className="toolbar-controls">
          <select
            className="form-select"
            style={{ width: "auto", minWidth: "205px", padding: "0.48rem 0.75rem" }}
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
<<<<<<< HEAD
            <Search size={16} />
=======
            <Search size={16} color="#64748B" />
>>>>>>> 32c9b694860aa3acaa5af55e240ea7cdcc8fe806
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
      <div className="card card-flush">
        {loading ? (
<<<<<<< HEAD
          <div className="card-loading">
            <div className="spinner" />
            <div>Loading payment history...</div>
          </div>
        ) : filteredTransactions.length === 0 ? (
          <div className="empty-state">
            <div className="empty-icon">
              <ReceiptIndianRupee size={24} />
            </div>
            <h3>No Payment Transactions Yet</h3>
            <p style={{ margin: "0 0 1.1rem", fontSize: "0.9rem" }}>
              {autopays.length === 0
=======
          <div className="loading-card">
            <div className="spinner" style={{ margin: "0 auto 0.75rem" }} />
            <div>Loading payment history...</div>
          </div>
        ) : filteredTransactions.length === 0 ? (
          <EmptyState
            icon={ReceiptIndianRupee}
            title="No Payment Transactions Yet"
            description={
              autopays.length === 0
>>>>>>> 32c9b694860aa3acaa5af55e240ea7cdcc8fe806
                ? "Add an autopay mandate first before recording payment transactions."
                : transactions.length === 0
                  ? "Record a payment on any mandate to build your verifiable ₹ debit history."
                  : "No transactions match your current filter or search."
            }
            action={
              autopays.length === 0 ? (
                <Link to="/autopays/new" className="btn btn-primary">
                  Create Mandate First
                </Link>
              ) : transactions.length === 0 ? (
                <button type="button" className="btn btn-primary" onClick={openRecordModal}>
                  <Plus size={16} />
                  <span>Record First Payment</span>
                </button>
              ) : (
                <button
                  type="button"
                  className="btn btn-secondary"
                  onClick={() => {
                    setStatusFilter("ALL");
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
                    <td className="td-primary mono" style={{ fontWeight: 600, fontSize: "0.84rem" }}>
                      {tx.transactionReference}
                    </td>
                    <td data-label="Merchant">
                      <div className="merchant-name">{tx.merchantName}</div>
                      <div className="merchant-sub">Mandate #{tx.autopayId}</div>
                    </td>
                    <td data-label="Amount" className="num" style={{ fontWeight: 700 }}>
                      {formatINR(tx.amount)}
                    </td>
                    <td data-label="Date">{formatDateDisplay(tx.transactionDate)}</td>
                    <td data-label="Status">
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
        subtitle="Log a payment transaction linked to one of your saved mandates."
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

          <div className="form-grid" style={{ marginBottom: "0.95rem" }}>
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

          <div className="form-grid" style={{ marginBottom: "0.95rem" }}>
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
              <strong>Rule:</strong> Recording a <strong>SUCCESSFUL</strong> payment updates the
              mandate&apos;s last payment date only, while <span>nextPaymentDate</span> stays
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
