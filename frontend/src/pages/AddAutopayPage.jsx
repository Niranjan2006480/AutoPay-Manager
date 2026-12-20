import React, { useMemo, useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import {
  AlertCircle,
  ArrowLeft,
  BellRing,
  Check,
  RotateCcw,
  ShieldCheck,
} from "lucide-react";
import { api } from "../api/apiClient";
import {
  formatCycleLabel,
  formatDateDisplay,
  formatINR,
  getTodayIsoDate,
  previewReminderMilestones,
  toMonthlyEquivalent,
} from "../utils/formatters";

const PAYMENT_METHODS = ["UPI", "Credit Card", "Debit Card", "Bank Account", "Other"];
const BILLING_CYCLES = ["WEEKLY", "MONTHLY", "QUARTERLY", "YEARLY"];

export default function AddAutopayPage({ onSessionExpired, showToast }) {
  const navigate = useNavigate();
  const [merchantName, setMerchantName] = useState("");
  const [amount, setAmount] = useState("");
  const [billingCycle, setBillingCycle] = useState("MONTHLY");
  const [paymentMethod, setPaymentMethod] = useState("UPI");
  const [nextPaymentDate, setNextPaymentDate] = useState(getTodayIsoDate());
  const [lastPaymentDate, setLastPaymentDate] = useState("");
  const [error, setError] = useState("");
  const [fieldErrors, setFieldErrors] = useState({});
  const [submitting, setSubmitting] = useState(false);

  const monthlyPreview = useMemo(
    () => toMonthlyEquivalent(amount, billingCycle),
    [amount, billingCycle]
  );

  const annualizedPreview = useMemo(() => monthlyPreview * 12, [monthlyPreview]);

  const reminderMilestones = useMemo(
    () => previewReminderMilestones(nextPaymentDate),
    [nextPaymentDate]
  );

  const handleReset = () => {
    setMerchantName("");
    setAmount("");
    setBillingCycle("MONTHLY");
    setPaymentMethod("UPI");
    setNextPaymentDate(getTodayIsoDate());
    setLastPaymentDate("");
    setError("");
    setFieldErrors({});
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError("");
    setFieldErrors({});

    const parsedAmount = Number(amount);
    if (!merchantName.trim()) {
      setFieldErrors({ merchantName: "Merchant name is required" });
      return;
    }
    if (Number.isNaN(parsedAmount) || parsedAmount <= 0) {
      setFieldErrors({ amount: "Amount must be greater than ₹0.00" });
      return;
    }
    if (!nextPaymentDate) {
      setFieldErrors({ nextPaymentDate: "Next payment date is required" });
      return;
    }

    setSubmitting(true);
    try {
      await api.createAutopay({
        merchantName: merchantName.trim(),
        amount: parsedAmount,
        billingCycle,
        nextPaymentDate,
        lastPaymentDate: lastPaymentDate || null,
        paymentMethod,
      });
      showToast(
        `Mandate for ${merchantName.trim()} created with automated reminders!`,
        "success"
      );
      navigate("/autopays", { replace: true });
    } catch (err) {
      if (err.status === 401) return onSessionExpired();
      setError(err.message || "Could not create autopay mandate.");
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
          <div className="page-eyebrow">Mandate Setup</div>
          <h1 className="page-title">Create New Autopay Mandate</h1>
          <p className="page-subtitle">
            Configure recurring billing terms and review the automated reminder schedule.
          </p>
        </div>
        <div className="header-actions">
          <Link to="/autopays" className="btn btn-secondary btn-pill">
            <ArrowLeft size={16} />
            <span>Back to My Autopays</span>
          </Link>
        </div>
      </div>

      <div className="builder-grid">
        {/* Form Card */}
        <div className="card">
          <div className="card-header-row" style={{ marginBottom: "1.1rem" }}>
            <div>
              <h3 className="card-title">Mandate Details</h3>
              <p className="card-subtitle">All new mandates start in ACTIVE status</p>
            </div>
          </div>

          {error && (
            <div className="alert-banner alert-error">
              <AlertCircle size={18} />
              <span>{error}</span>
            </div>
          )}

          <form onSubmit={handleSubmit} noValidate>
            <div className="form-grid" style={{ marginBottom: "0.95rem" }}>
              <div className="form-group">
                <label className="form-label" htmlFor="ap-merchant">
                  Merchant / Provider Name
                </label>
                <input
                  id="ap-merchant"
                  type="text"
                  className="form-input"
                  placeholder="Enter merchant or service name"
                  value={merchantName}
                  onChange={(e) => setMerchantName(e.target.value)}
                  required
                />
                {fieldErrors.merchantName && (
                  <span className="field-error">{fieldErrors.merchantName}</span>
                )}
              </div>

              <div className="form-group">
                <label className="form-label" htmlFor="ap-amount">
                  Recurring Amount (₹)
                </label>
                <input
                  id="ap-amount"
                  type="number"
                  step="0.01"
                  min="0.01"
                  className="form-input"
                  placeholder="0.00"
                  value={amount}
                  onChange={(e) => setAmount(e.target.value)}
                  required
                />
                {fieldErrors.amount && <span className="field-error">{fieldErrors.amount}</span>}
              </div>
            </div>

            <div className="form-grid" style={{ marginBottom: "0.95rem" }}>
              <div className="form-group">
                <label className="form-label" htmlFor="ap-cycle">
                  Billing Cycle
                </label>
                <select
                  id="ap-cycle"
                  className="form-select"
                  value={billingCycle}
                  onChange={(e) => setBillingCycle(e.target.value)}
                >
                  {BILLING_CYCLES.map((cycle) => (
                    <option key={cycle} value={cycle}>
                      {formatCycleLabel(cycle)}
                    </option>
                  ))}
                </select>
                {fieldErrors.billingCycle && (
                  <span className="field-error">{fieldErrors.billingCycle}</span>
                )}
              </div>

              <div className="form-group">
                <label className="form-label" htmlFor="ap-method">
                  Payment Method
                </label>
                <select
                  id="ap-method"
                  className="form-select"
                  value={paymentMethod}
                  onChange={(e) => setPaymentMethod(e.target.value)}
                >
                  {PAYMENT_METHODS.map((method) => (
                    <option key={method} value={method}>
                      {method}
                    </option>
                  ))}
                </select>
                {fieldErrors.paymentMethod && (
                  <span className="field-error">{fieldErrors.paymentMethod}</span>
                )}
              </div>
            </div>

            <div className="form-grid" style={{ marginBottom: "1.35rem" }}>
              <div className="form-group">
                <label className="form-label" htmlFor="ap-next-date">
                  Next Payment Date
                </label>
                <input
                  id="ap-next-date"
                  type="date"
                  className="form-input"
                  min={getTodayIsoDate()}
                  value={nextPaymentDate}
                  onChange={(e) => setNextPaymentDate(e.target.value)}
                  required
                />
                {fieldErrors.nextPaymentDate && (
                  <span className="field-error">{fieldErrors.nextPaymentDate}</span>
                )}
              </div>

              <div className="form-group">
                <label className="form-label" htmlFor="ap-last-date">
                  Last Payment Date (Optional)
                </label>
                <input
                  id="ap-last-date"
                  type="date"
                  className="form-input"
                  value={lastPaymentDate}
                  onChange={(e) => setLastPaymentDate(e.target.value)}
                />
                <span className="form-hint">Leave blank if this mandate has not billed yet.</span>
              </div>
            </div>

            <div className="action-row">
              <button type="submit" className="btn btn-primary" disabled={submitting}>
                <Check size={16} />
                <span>{submitting ? "Saving Mandate..." : "Save Autopay Mandate"}</span>
              </button>
              <button type="button" className="btn btn-secondary" onClick={handleReset}>
                <RotateCcw size={15} />
                <span>Clear Form</span>
              </button>
            </div>
          </form>
        </div>

        {/* Live Mandate Summary + Automated Reminder Schedule */}
        <div>
          <div className="mandate-preview-card">
            <div className="mandate-chip-row">
              <span className="mandate-kicker">Mandate Summary</span>
              <span className="badge badge-success">
                <span className="badge-dot" />
                ACTIVE
              </span>
            </div>

            <div className="mandate-merchant">
              {merchantName.trim() || "New Merchant Mandate"}
            </div>

            <div className="mandate-amount-row">
              <span className="mandate-amount num">{formatINR(amount || 0)}</span>
              <span className="mandate-cycle">/ {formatCycleLabel(billingCycle)}</span>
            </div>

            <div className="mandate-meta-grid">
              <div>
                <div className="mandate-meta-label">Monthly Budget Impact</div>
                <div className="num" style={{ fontWeight: 600 }}>
                  {formatINR(monthlyPreview)} / mo
                </div>
              </div>
              <div>
                <div className="mandate-meta-label">Annualized Projection</div>
                <div className="num" style={{ fontWeight: 600 }}>
                  {formatINR(annualizedPreview)} / yr
                </div>
              </div>
              <div>
                <div className="mandate-meta-label">Funding Source</div>
                <div style={{ fontWeight: 600 }}>{paymentMethod}</div>
              </div>
              <div>
<<<<<<< HEAD
                <div className="mandate-meta-label">NEXT DEBIT DATE</div>
                <div>{formatDateDisplay(nextPaymentDate)}</div>
              </div>
              <div>
                <div className="mandate-meta-label">ALERT ENGINE</div>
                <div className="inline-icon-label">
                  <ShieldCheck size={13} className="text-mist" /> 9:00 AM IST
=======
                <div className="mandate-meta-label">Next Debit Date</div>
                <div style={{ display: "inline-flex", alignItems: "center", gap: "0.35rem" }}>
                  <ShieldCheck size={13} color="#5EEAD4" />
                  <span>{formatDateDisplay(nextPaymentDate)}</span>
>>>>>>> 32c9b694860aa3acaa5af55e240ea7cdcc8fe806
                </div>
              </div>
            </div>
          </div>

          <div className="card">
            <div className="card-header-row" style={{ marginBottom: "0.8rem" }}>
              <div>
<<<<<<< HEAD
                <h3 className="card-title inline-icon-label">
                  <BellRing size={16} className="text-accent" />
                  <span>Auto-Generated Reminders</span>
=======
                <h3
                  className="card-title"
                  style={{ display: "flex", alignItems: "center", gap: "0.45rem" }}
                >
                  <BellRing size={16} color="#0F766E" />
                  <span>Scheduled Reminder Timeline</span>
>>>>>>> 32c9b694860aa3acaa5af55e240ea7cdcc8fe806
                </h3>
                <p className="card-subtitle">
                  Past reminder dates are skipped automatically
                </p>
              </div>
            </div>

            <div className="timeline-list">
              {reminderMilestones.map((m) => (
                <div className="timeline-item" key={m.daysBefore}>
                  <div>
<<<<<<< HEAD
                    <div className="merchant-name">{m.label}</div>
                    <div className="merchant-sub">
=======
                    <div style={{ fontWeight: 600, fontSize: "0.86rem", color: "var(--text-primary)" }}>
                      {m.label}
                    </div>
                    <div style={{ fontSize: "0.76rem", color: "var(--text-muted)" }}>
>>>>>>> 32c9b694860aa3acaa5af55e240ea7cdcc8fe806
                      {formatDateDisplay(m.dateIso)}
                    </div>
                  </div>
                  {m.isPast ? (
                    <span className="badge badge-neutral">SKIPPED (PAST)</span>
                  ) : (
                    <span className="badge badge-info">SCHEDULED</span>
                  )}
                </div>
              ))}
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}
