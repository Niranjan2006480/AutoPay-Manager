import React, { useCallback, useEffect, useMemo, useState } from "react";
import { Link, useSearchParams } from "react-router-dom";
import {
  AlertTriangle,
  CheckCircle2,
  Clock,
  Download,
  Edit3,
  Info,
  Plus,
  ReceiptIndianRupee,
  RefreshCw,
  RotateCcw,
  Search,
  XCircle,
} from "lucide-react";
import { api } from "../api/apiClient";
import Modal from "../components/Modal";
import StatusBadge from "../components/StatusBadge";
import {
  formatCurrency,
  formatDateDisplay,
  formatINR,
  generateTransactionReference,
  getTodayIsoDate,
  PAYMENT_METHODS,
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
  const [startDate, setStartDate] = useState("");
  const [endDate, setEndDate] = useState("");
  const [exporting, setExporting] = useState(false);

  // Record / Edit Payment Modal state
  const [modalOpen, setModalOpen] = useState(false);
  const [editingTx, setEditingTx] = useState(null);
  const [form, setForm] = useState({
    autopayId: "",
    amount: "",
    currency: "INR",
    paymentMethod: "UPI",
    transactionDate: getTodayIsoDate(),
    transactionStatus: "SUCCESSFUL",
    transactionReference: generateTransactionReference(),
    description: "",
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
      setAutopays(Array.isArray(autopayList) ? autopayList : []);
      setTransactions(Array.isArray(txList) ? txList : []);
    } catch (err) {
      if (err.status === 401) return onSessionExpired();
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
      REFUNDED: transactions.filter((t) => t.transactionStatus === "REFUNDED").length,
      UPCOMING: autopays.filter(
        (a) => a.status === "ACTIVE" && a.nextPaymentDate && String(a.nextPaymentDate) >= getTodayIsoDate()
      ).length,
    }),
    [transactions, autopays]
  );

  const upcomingPayments = useMemo(() => {
    const today = getTodayIsoDate();
    const q = searchQuery.trim().toLowerCase();
    return autopays
      .filter((a) => a.status === "ACTIVE" && a.nextPaymentDate && String(a.nextPaymentDate) >= today)
      .filter((a) => !q || (a.merchantName || "").toLowerCase().includes(q))
      .sort((a, b) => String(a.nextPaymentDate).localeCompare(String(b.nextPaymentDate)));
  }, [autopays, searchQuery]);

  const filteredTransactions = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    return transactions.filter((tx) => {
      const matchesStatus = statusFilter === "ALL" || tx.transactionStatus === statusFilter;
      const matchesStart = !startDate || String(tx.transactionDate) >= startDate;
      const matchesEnd = !endDate || String(tx.transactionDate) <= endDate;
      const matchesSearch =
        !q ||
        (tx.merchantName || "").toLowerCase().includes(q) ||
        (tx.transactionReference || "").toLowerCase().includes(q) ||
        (tx.description || "").toLowerCase().includes(q);
      return matchesStatus && matchesStart && matchesEnd && matchesSearch;
    });
  }, [transactions, statusFilter, startDate, endDate, searchQuery]);

  const successfulTotal = useMemo(() => {
    return filteredTransactions
      .filter((t) => t.transactionStatus === "SUCCESSFUL")
      .reduce((sum, t) => sum + Number(t.amount || 0), 0);
  }, [filteredTransactions]);

  const refundedTotal = useMemo(() => {
    return filteredTransactions
      .filter((t) => t.transactionStatus === "REFUNDED")
      .reduce((sum, t) => sum + Number(t.amount || 0), 0);
  }, [filteredTransactions]);

  const openRecordModal = () => {
    setEditingTx(null);
    const defaultAutopay =
      selectedAutopayId !== "ALL"
        ? autopays.find((a) => String(a.id) === String(selectedAutopayId))
        : autopays[0];

    setForm({
      autopayId: defaultAutopay ? String(defaultAutopay.id) : "",
      amount: defaultAutopay ? String(defaultAutopay.amount) : "",
      currency: defaultAutopay?.currency || "INR",
      paymentMethod: defaultAutopay?.paymentMethod || "UPI",
      transactionDate: getTodayIsoDate(),
      transactionStatus: "SUCCESSFUL",
      transactionReference: generateTransactionReference(),
      description: "",
    });
    setFormError("");
    setFieldErrors({});
    setModalOpen(true);
  };

  const openEditModal = (tx) => {
    setEditingTx(tx);
    setForm({
      autopayId: String(tx.autopayId || ""),
      amount: String(tx.amount || ""),
      currency: tx.currency || "INR",
      paymentMethod: tx.paymentMethod || "UPI",
      transactionDate: tx.transactionDate || getTodayIsoDate(),
      transactionStatus: tx.transactionStatus || "SUCCESSFUL",
      transactionReference: tx.transactionReference || "",
      description: tx.description || "",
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
      currency: chosen?.currency || prev.currency,
      paymentMethod: chosen?.paymentMethod || prev.paymentMethod,
    }));
  };

  const handleExportCsv = async () => {
    setExporting(true);
    try {
      await api.exportTransactionsCsv({
        autopayId: selectedAutopayId !== "ALL" ? selectedAutopayId : undefined,
        status: statusFilter !== "ALL" ? statusFilter : undefined,
        q: searchQuery.trim() || undefined,
        startDate: startDate || undefined,
        endDate: endDate || undefined,
      });
      showToast("CSV export downloaded.", "success");
    } catch (err) {
      if (err.status === 401) return onSessionExpired();
      showToast(err.message || "CSV export failed", "error");
    } finally {
      setExporting(false);
    }
  };

  const handleSubmitTransaction = async (e) => {
    e.preventDefault();
    setFormError("");
    setFieldErrors({});

    if (!editingTx && !form.autopayId) {
      setFieldErrors({ autopayId: "Please select an autopay mandate" });
      return;
    }
    const parsedAmount = Number(form.amount);
    if (Number.isNaN(parsedAmount) || parsedAmount <= 0) {
      setFieldErrors({ amount: "Amount must be greater than zero" });
      return;
    }
    if (!form.transactionReference.trim()) {
      setFieldErrors({ transactionReference: "Transaction reference is required" });
      return;
    }

    setSubmitting(true);
    try {
      if (editingTx) {
        await api.updateTransaction(editingTx.id, {
          amount: parsedAmount,
          currency: form.currency,
          paymentMethod: form.paymentMethod,
          transactionDate: form.transactionDate || getTodayIsoDate(),
          transactionStatus: form.transactionStatus,
          transactionReference: form.transactionReference.trim(),
          description: form.description.trim() || null,
        });
        showToast("Transaction updated successfully.", "success");
      } else {
        await api.createTransaction({
          autopayId: Number(form.autopayId),
          amount: parsedAmount,
          currency: form.currency,
          paymentMethod: form.paymentMethod,
          transactionDate: form.transactionDate || getTodayIsoDate(),
          transactionStatus: form.transactionStatus,
          transactionReference: form.transactionReference.trim(),
          description: form.description.trim() || null,
          manualEntry: true,
        });
        showToast(
          form.transactionStatus === "SUCCESSFUL"
            ? "Payment recorded! Mandate lastPaymentDate updated cleanly."
            : `Transaction logged with status ${form.transactionStatus}.`,
          "success"
        );
      }
      setModalOpen(false);
      await loadData();
    } catch (err) {
      if (err.status === 401) return onSessionExpired();
      setFormError(err.message || "Failed to save payment transaction.");
      if (err.validationErrors) setFieldErrors(err.validationErrors);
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
            Track, filter, edit, and export manual payment records. Payments are never auto-marked successful when due dates pass.
          </p>
        </div>
        <div className="header-actions">
          <button
            type="button"
            className="btn btn-secondary btn-pill"
            onClick={handleExportCsv}
            disabled={exporting || filteredTransactions.length === 0}
          >
            <Download size={15} />
            <span>{exporting ? "Exporting..." : "Export CSV"}</span>
          </button>
          <button
            type="button"
            className="btn btn-primary btn-pill"
            onClick={openRecordModal}
            disabled={autopays.length === 0}
          >
            <Plus size={16} />
            <span>Record Payment</span>
          </button>
        </div>
      </div>

      {/* Summary Cards */}
      <div className="kpi-grid">
        <div className="kpi-card kpi-card-hero">
          <div className="kpi-hero-rupee"><CheckCircle2 size={28} /></div>
          <div className="kpi-hero-body">
            <div className="kpi-label">Successful Payments Volume</div>
            <div className="kpi-value num">{formatINR(successfulTotal)}</div>
            <div className="kpi-foot">{counts.SUCCESSFUL} settled transaction(s)</div>
          </div>
        </div>

        <div className="kpi-card">
          <div className="kpi-top">
            <span className="kpi-label">Pending / Refunded</span>
            <span className="kpi-icon kpi-icon-peach"><Clock size={18} /></span>
          </div>
          <div className="kpi-value num">{counts.PENDING} / {counts.REFUNDED}</div>
          <div className="kpi-foot num">Refunded total: {formatINR(refundedTotal)}</div>
        </div>

        <div className="kpi-card">
          <div className="kpi-top">
            <span className="kpi-label">Failed Attempts</span>
            <span className="kpi-icon kpi-icon-danger"><XCircle size={18} /></span>
          </div>
          <div className="kpi-value num">{counts.FAILED}</div>
          <div className="kpi-foot">Preserved for audit &amp; reconciliation</div>
        </div>
      </div>

      {/* Filter Bar */}
      <div className="toolbar" style={{ flexWrap: "wrap", gap: "0.65rem" }}>
        <div className="tab-group">
          {["ALL", "SUCCESSFUL", "FAILED", "PENDING", "REFUNDED", "UPCOMING"].map((tab) => (
            <button
              key={tab}
              type="button"
              className={`tab-btn ${statusFilter === tab ? "tab-btn-active" : ""}`}
              onClick={() => setStatusFilter(tab)}
            >
              <span>{tab === "ALL" ? "All" : tab === "UPCOMING" ? "Upcoming" : tab}</span>
              <span className="tab-count num">{counts[tab]}</span>
            </button>
          ))}
        </div>

        <div style={{ display: "flex", gap: "0.5rem", flexWrap: "wrap", alignItems: "center" }}>
          <select
            className="form-select"
            style={{ width: "auto", minWidth: "170px", padding: "0.42rem 0.65rem" }}
            value={selectedAutopayId}
            onChange={(e) => handleAutopayFilterChange(e.target.value)}
            aria-label="Filter by mandate"
          >
            <option value="ALL">All Subscriptions</option>
            {autopays.map((ap) => (
              <option key={ap.id} value={String(ap.id)}>
                {ap.merchantName}
              </option>
            ))}
          </select>

          <input
            type="date"
            className="form-input"
            style={{ width: "auto", padding: "0.4rem 0.6rem" }}
            value={startDate}
            onChange={(e) => setStartDate(e.target.value)}
            aria-label="Start date"
          />
          <input
            type="date"
            className="form-input"
            style={{ width: "auto", padding: "0.4rem 0.6rem" }}
            value={endDate}
            onChange={(e) => setEndDate(e.target.value)}
            aria-label="End date"
          />
          {(startDate || endDate) && (
            <button
              type="button"
              className="btn btn-sm btn-ghost"
              onClick={() => { setStartDate(""); setEndDate(""); }}
              title="Clear date range"
            >
              <RotateCcw size={13} />
            </button>
          )}

          <div className="search-box">
            <Search size={16} />
            <input
              type="text"
              placeholder="Search ref or merchant..."
              value={searchQuery}
              onChange={(e) => setSearchQuery(e.target.value)}
            />
          </div>
        </div>
      </div>

      {/* Table / Upcoming Payments View */}
      <div className="card card-flush section-fade-in">
        {loading ? (
          <div className="card-loading"><div className="spinner" /><div>Loading payment history...</div></div>
        ) : statusFilter === "UPCOMING" ? (
          upcomingPayments.length === 0 ? (
            <div className="empty-state">
              <div className="empty-icon"><Clock size={24} /></div>
              <h3>No Upcoming Payments</h3>
              <p style={{ margin: 0, fontSize: "0.9rem" }}>Active subscriptions with future due dates appear here.</p>
            </div>
          ) : (
            <div className="table-wrap">
              <table className="data-table">
                <thead>
                  <tr>
                    <th>Merchant</th>
                    <th>Amount</th>
                    <th>Due Date</th>
                    <th>Payment Method</th>
                    <th>Status</th>
                  </tr>
                </thead>
                <tbody>
                  {upcomingPayments.map((ap) => (
                    <tr key={ap.id} className="row-fade-in">
                      <td>
                        <Link to={`/autopays/${ap.id}`} className="merchant-name" style={{ color: "inherit", textDecoration: "none" }}>
                          {ap.merchantName}
                        </Link>
                        <div className="merchant-sub">{ap.category || "Other"}</div>
                      </td>
                      <td className="num fw-700">{formatCurrency(ap.amount, ap.currency)}</td>
                      <td>{formatDateDisplay(ap.nextPaymentDate)}</td>
                      <td>{ap.paymentMethod}</td>
                      <td><StatusBadge status="ACTIVE" label="UPCOMING" /></td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )
        ) : filteredTransactions.length === 0 ? (
          <div className="empty-state">
            <div className="empty-icon"><ReceiptIndianRupee size={24} /></div>
            <h3>No Payment Transactions Yet</h3>
            <p style={{ margin: "0 0 1.1rem", fontSize: "0.9rem" }}>
              {autopays.length === 0
                ? "Add an autopay mandate first before recording payment transactions."
                : "No transactions match your filters."}
            </p>
            {autopays.length === 0 ? (
              <Link to="/autopays/new" className="btn btn-primary">Create Mandate First</Link>
            ) : (
              <button type="button" className="btn btn-primary" onClick={openRecordModal}>
                <Plus size={16} /> Record First Payment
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
                  <th>Amount</th>
                  <th>Date</th>
                  <th>Method / Entry</th>
                  <th>Status</th>
                  <th>Actions</th>
                </tr>
              </thead>
              <tbody>
                {filteredTransactions.map((tx) => (
                  <tr key={tx.id}>
                    <td className="mono fs-sm fw-600">{tx.transactionReference}</td>
                    <td>
                      <div className="merchant-name">{tx.merchantName}</div>
                      <div className="merchant-sub">
                        {tx.description || `Mandate #${tx.autopayId}`}
                      </div>
                    </td>
                    <td className="num fw-700">{formatCurrency(tx.amount, tx.currency)}</td>
                    <td>{formatDateDisplay(tx.transactionDate)}</td>
                    <td>
                      <div className="fs-sm">{tx.paymentMethod || "—"}</div>
                      {tx.manualEntry !== false && (
                        <span className="badge badge-neutral" style={{ marginTop: "0.2rem", fontSize: "0.68rem" }}>
                          Manual entry
                        </span>
                      )}
                    </td>
                    <td><StatusBadge status={tx.transactionStatus} /></td>
                    <td>
                      <button
                        type="button"
                        className="btn btn-sm btn-secondary"
                        onClick={() => openEditModal(tx)}
                      >
                        <Edit3 size={13} /> Edit
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>

      {/* Add / Edit Transaction Modal */}
      <Modal
        isOpen={modalOpen}
        onClose={() => setModalOpen(false)}
        title={editingTx ? "Edit Transaction" : "Record Payment Transaction"}
        subtitle={
          editingTx
            ? `Updating manual entry ${editingTx.transactionReference}`
            : "Creates a manually entered transaction row in MySQL."
        }
      >
        {formError && (
          <div className="alert-banner alert-error"><AlertTriangle size={17} /><span>{formError}</span></div>
        )}

        <form onSubmit={handleSubmitTransaction} noValidate>
          {!editingTx && (
            <div className="form-group">
              <label className="form-label" htmlFor="tx-autopay">Autopay Mandate</label>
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
                    {ap.merchantName} — {formatCurrency(ap.amount, ap.currency)} ({ap.status})
                  </option>
                ))}
              </select>
              {fieldErrors.autopayId && <span className="field-error">{fieldErrors.autopayId}</span>}
            </div>
          )}

          <div className="form-grid" style={{ marginBottom: "0.9rem" }}>
            <div className="form-group">
              <label className="form-label" htmlFor="tx-amount">Paid Amount</label>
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
              <label className="form-label" htmlFor="tx-date">Transaction Date</label>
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
              <label className="form-label" htmlFor="tx-status">Payment Status</label>
              <select
                id="tx-status"
                className="form-select"
                value={form.transactionStatus}
                onChange={(e) => setForm({ ...form, transactionStatus: e.target.value })}
              >
                <option value="SUCCESSFUL">SUCCESSFUL</option>
                <option value="PENDING">PENDING</option>
                <option value="FAILED">FAILED</option>
                <option value="REFUNDED">REFUNDED</option>
              </select>
            </div>

            <div className="form-group">
              <label className="form-label" htmlFor="tx-method">Payment Method</label>
              <select
                id="tx-method"
                className="form-select"
                value={form.paymentMethod}
                onChange={(e) => setForm({ ...form, paymentMethod: e.target.value })}
              >
                {PAYMENT_METHODS.map((m) => <option key={m} value={m}>{m}</option>)}
              </select>
            </div>
          </div>

          <div className="form-group" style={{ marginBottom: "0.9rem" }}>
            <label className="form-label" htmlFor="tx-ref">Transaction Reference</label>
            <div style={{ display: "flex", gap: "0.4rem" }}>
              <input
                id="tx-ref"
                type="text"
                className="form-input mono"
                value={form.transactionReference}
                onChange={(e) => setForm({ ...form, transactionReference: e.target.value })}
                required
              />
              {!editingTx && (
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
              )}
            </div>
            {fieldErrors.transactionReference && (
              <span className="field-error">{fieldErrors.transactionReference}</span>
            )}
          </div>

          <div className="form-group" style={{ marginBottom: "0.9rem" }}>
            <label className="form-label" htmlFor="tx-desc">Description (Optional)</label>
            <input
              id="tx-desc"
              type="text"
              className="form-input"
              placeholder="Optional note or invoice detail"
              value={form.description}
              onChange={(e) => setForm({ ...form, description: e.target.value })}
            />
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
            <button type="button" className="btn btn-secondary" onClick={() => setModalOpen(false)}>
              Cancel
            </button>
            <button type="submit" className="btn btn-primary" disabled={submitting}>
              <ReceiptIndianRupee size={16} />
              <span>{submitting ? "Saving..." : editingTx ? "Save Changes" : "Confirm & Record Payment"}</span>
            </button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
