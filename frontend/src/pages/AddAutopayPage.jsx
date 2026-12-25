import React, { useEffect, useMemo, useState } from "react";
import { Link, useNavigate, useParams } from "react-router-dom";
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
  BILLING_CYCLES,
  CURRENCIES,
  formatCurrency,
  formatCycleLabel,
  formatDateDisplay,
  getTodayIsoDate,
  PAYMENT_METHODS,
  previewReminderMilestones,
  SUBSCRIPTION_CATEGORIES,
  toMonthlyEquivalent,
  toYearlyEquivalent,
} from "../utils/formatters";

export default function AddAutopayPage({ onSessionExpired, showToast }) {
  const { id } = useParams();
  const isEditMode = Boolean(id);
  const navigate = useNavigate();

  const [loadingExisting, setLoadingExisting] = useState(isEditMode);
  const [merchantName, setMerchantName] = useState("");
  const [description, setDescription] = useState("");
  const [category, setCategory] = useState("Entertainment");
  const [amount, setAmount] = useState("");
  const [currency, setCurrency] = useState("INR");
  const [billingCycle, setBillingCycle] = useState("MONTHLY");
  const [customIntervalDays, setCustomIntervalDays] = useState("30");
  const [paymentMethod, setPaymentMethod] = useState("UPI");
  const [startDate, setStartDate] = useState(getTodayIsoDate());
  const [nextPaymentDate, setNextPaymentDate] = useState(getTodayIsoDate());
  const [lastPaymentDate, setLastPaymentDate] = useState("");
  const [notes, setNotes] = useState("");
  const [error, setError] = useState("");
  const [fieldErrors, setFieldErrors] = useState({});
  const [submitting, setSubmitting] = useState(false);

  useEffect(() => {
    if (!isEditMode) return;
    let active = true;
    async function load() {
      setLoadingExisting(true);
      try {
        const ap = await api.getAutopayById(id);
        if (!active) return;
        setMerchantName(ap.merchantName || "");
        setDescription(ap.description || "");
        setCategory(ap.category || "Other");
        setAmount(ap.amount !== null && ap.amount !== undefined ? String(ap.amount) : "");
        setCurrency(ap.currency || "INR");
        setBillingCycle(ap.billingCycle || "MONTHLY");
        setCustomIntervalDays(ap.customIntervalDays ? String(ap.customIntervalDays) : "30");
        setPaymentMethod(ap.paymentMethod || "UPI");
        setStartDate(ap.startDate || ap.nextPaymentDate || getTodayIsoDate());
        setNextPaymentDate(ap.nextPaymentDate || getTodayIsoDate());
        setLastPaymentDate(ap.lastPaymentDate || "");
        setNotes(ap.notes || "");
      } catch (err) {
        if (err.status === 401) return onSessionExpired();
        setError(err.message || "Failed to load subscription for editing.");
      } finally {
        if (active) setLoadingExisting(false);
      }
    }
    load();
    return () => {
      active = false;
    };
  }, [id, isEditMode, onSessionExpired]);

  const monthlyPreview = useMemo(
    () => toMonthlyEquivalent(amount, billingCycle, customIntervalDays),
    [amount, billingCycle, customIntervalDays]
  );

  const yearlyPreview = useMemo(
    () => toYearlyEquivalent(amount, billingCycle, customIntervalDays),
    [amount, billingCycle, customIntervalDays]
  );

  const reminderMilestones = useMemo(
    () => previewReminderMilestones(nextPaymentDate, [7, 1, 0]),
    [nextPaymentDate]
  );

  const handleReset = () => {
    setMerchantName("");
    setDescription("");
    setCategory("Entertainment");
    setAmount("");
    setCurrency("INR");
    setBillingCycle("MONTHLY");
    setCustomIntervalDays("30");
    setPaymentMethod("UPI");
    setStartDate(getTodayIsoDate());
    setNextPaymentDate(getTodayIsoDate());
    setLastPaymentDate("");
    setNotes("");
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
      setFieldErrors({ amount: "Amount must be greater than zero" });
      return;
    }
    if (billingCycle === "CUSTOM" && (!customIntervalDays || Number(customIntervalDays) < 1)) {
      setFieldErrors({ customIntervalDays: "Custom interval must be at least 1 day" });
      return;
    }
    if (!nextPaymentDate) {
      setFieldErrors({ nextPaymentDate: "Next payment date is required" });
      return;
    }

    const payload = {
      merchantName: merchantName.trim(),
      description: description.trim() || null,
      category,
      amount: parsedAmount,
      currency,
      billingCycle,
      customIntervalDays: billingCycle === "CUSTOM" ? Number(customIntervalDays) : null,
      startDate: startDate || null,
      nextPaymentDate,
      lastPaymentDate: lastPaymentDate || null,
      paymentMethod,
      notes: notes.trim() || null,
    };

    setSubmitting(true);
    try {
      if (isEditMode) {
        await api.updateAutopay(id, payload);
        showToast(`${merchantName.trim()} updated successfully!`, "success");
        navigate(`/autopays/${id}`, { replace: true });
      } else {
        await api.createAutopay(payload);
        showToast(
          `Mandate for ${merchantName.trim()} created with automated reminders!`,
          "success"
        );
        navigate("/autopays", { replace: true });
      }
    } catch (err) {
      if (err.status === 401) return onSessionExpired();
      setError(err.message || "Could not save autopay mandate.");
      if (err.validationErrors) {
        setFieldErrors(err.validationErrors);
      }
    } finally {
      setSubmitting(false);
    }
  };

  if (loadingExisting) {
    return (
      <div className="card card-loading">
        <div className="spinner" />
        <div>Loading subscription details...</div>
      </div>
    );
  }

  return (
    <div>
      <div className="page-header">
        <div>
          <div className="page-eyebrow">Mandate Setup</div>
          <h1 className="page-title">
            {isEditMode ? `Edit Subscription` : "Create New Autopay Mandate"}
          </h1>
          <p className="page-subtitle">
            {isEditMode
              ? "Update recurring terms. Changing the amount automatically records price history."
              : "Configure recurring billing details and preview the automated reminder schedule."}
          </p>
        </div>
        <div className="header-actions">
          <Link to={isEditMode ? `/autopays/${id}` : "/autopays"} className="btn btn-secondary btn-pill">
            <ArrowLeft size={16} />
            <span>{isEditMode ? "Back to Details" : "Back to My Autopays"}</span>
          </Link>
        </div>
      </div>

      <div className="builder-grid">
        <div className="card">
          <h3 className="card-title" style={{ marginBottom: "1rem" }}>
            Mandate Details
          </h3>

          {error && (
            <div className="alert-banner alert-error">
              <AlertCircle size={18} />
              <span>{error}</span>
            </div>
          )}

          <form onSubmit={handleSubmit} noValidate>
            <div className="form-grid" style={{ marginBottom: "0.9rem" }}>
              <div className="form-group">
                <label className="form-label" htmlFor="ap-merchant">
                  Merchant / Provider Name
                </label>
                <input
                  id="ap-merchant"
                  type="text"
                  className="form-input"
                  placeholder="e.g. JioFiber, Netflix India, LIC, Rent"
                  value={merchantName}
                  onChange={(e) => setMerchantName(e.target.value)}
                  required
                />
                {fieldErrors.merchantName && (
                  <span className="field-error">{fieldErrors.merchantName}</span>
                )}
              </div>

              <div className="form-group">
                <label className="form-label" htmlFor="ap-category">
                  Category
                </label>
                <select
                  id="ap-category"
                  className="form-select"
                  value={category}
                  onChange={(e) => setCategory(e.target.value)}
                >
                  {SUBSCRIPTION_CATEGORIES.map((c) => (
                    <option key={c} value={c}>{c}</option>
                  ))}
                </select>
              </div>
            </div>

            <div className="form-group" style={{ marginBottom: "0.9rem" }}>
              <label className="form-label" htmlFor="ap-desc">
                Description (Optional)
              </label>
              <input
                id="ap-desc"
                type="text"
                className="form-input"
                placeholder="e.g. Family 4K plan, Annual cloud backup"
                value={description}
                onChange={(e) => setDescription(e.target.value)}
              />
            </div>

            <div className="form-grid" style={{ marginBottom: "0.9rem" }}>
              <div className="form-group">
                <label className="form-label" htmlFor="ap-amount">
                  Recurring Amount
                </label>
                <input
                  id="ap-amount"
                  type="number"
                  step="0.01"
                  min="0.01"
                  className="form-input"
                  placeholder="e.g. 999.00"
                  value={amount}
                  onChange={(e) => setAmount(e.target.value)}
                  required
                />
                {fieldErrors.amount && <span className="field-error">{fieldErrors.amount}</span>}
              </div>

              <div className="form-group">
                <label className="form-label" htmlFor="ap-currency">
                  Currency
                </label>
                <select
                  id="ap-currency"
                  className="form-select"
                  value={currency}
                  onChange={(e) => setCurrency(e.target.value)}
                >
                  {CURRENCIES.map((c) => (
                    <option key={c} value={c}>{c}</option>
                  ))}
                </select>
              </div>
            </div>

            <div className="form-grid" style={{ marginBottom: "0.9rem" }}>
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
              </div>
            </div>

            {billingCycle === "CUSTOM" && (
              <div className="form-group" style={{ marginBottom: "0.9rem" }}>
                <label className="form-label" htmlFor="ap-custom-days">
                  Custom Interval (Days)
                </label>
                <input
                  id="ap-custom-days"
                  type="number"
                  min="1"
                  max="3650"
                  className="form-input"
                  value={customIntervalDays}
                  onChange={(e) => setCustomIntervalDays(e.target.value)}
                  required
                />
                {fieldErrors.customIntervalDays && (
                  <span className="field-error">{fieldErrors.customIntervalDays}</span>
                )}
              </div>
            )}

            <div className="form-grid" style={{ marginBottom: "0.9rem" }}>
              <div className="form-group">
                <label className="form-label" htmlFor="ap-start-date">
                  Start Date
                </label>
                <input
                  id="ap-start-date"
                  type="date"
                  className="form-input"
                  value={startDate}
                  onChange={(e) => setStartDate(e.target.value)}
                />
              </div>

              <div className="form-group">
                <label className="form-label" htmlFor="ap-next-date">
                  Next Payment Date
                </label>
                <input
                  id="ap-next-date"
                  type="date"
                  className="form-input"
                  value={nextPaymentDate}
                  onChange={(e) => setNextPaymentDate(e.target.value)}
                  required
                />
                {fieldErrors.nextPaymentDate && (
                  <span className="field-error">{fieldErrors.nextPaymentDate}</span>
                )}
              </div>
            </div>

            {!isEditMode && (
              <div className="form-group" style={{ marginBottom: "0.9rem" }}>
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
            )}

            <div className="form-group" style={{ marginBottom: "1.25rem" }}>
              <label className="form-label" htmlFor="ap-notes">
                Notes (Optional)
              </label>
              <input
                id="ap-notes"
                type="text"
                className="form-input"
                placeholder="Account ID, renewal terms, cancellation instructions..."
                value={notes}
                onChange={(e) => setNotes(e.target.value)}
              />
            </div>

            <div className="action-row">
              <button type="submit" className="btn btn-primary" disabled={submitting}>
                <Check size={16} />
                <span>
                  {submitting
                    ? "Saving Mandate..."
                    : isEditMode
                    ? "Save Changes"
                    : "Save Autopay Mandate"}
                </span>
              </button>
              {!isEditMode && (
                <button type="button" className="btn btn-secondary" onClick={handleReset}>
                  <RotateCcw size={15} />
                  <span>Clear Form</span>
                </button>
              )}
            </div>
          </form>
        </div>

        <div>
          <div className="mandate-preview-card">
            <div className="mandate-chip-row">
              <span className="mandate-kicker">LIVE MANDATE PREVIEW</span>
              <span className="badge badge-success">
                <span className="badge-dot" />
                {category.toUpperCase()}
              </span>
            </div>

            <div className="mandate-merchant">{merchantName.trim() || "Merchant Name"}</div>

            <div className="mandate-amount-row">
              <span className="mandate-amount num">{formatCurrency(amount || 0, currency)}</span>
              <span className="mandate-cycle">/ {formatCycleLabel(billingCycle, customIntervalDays)}</span>
            </div>

            <div className="mandate-meta-grid">
              <div>
                <div className="mandate-meta-label">MONTHLY BUDGET IMPACT</div>
                <div className="num" style={{ fontWeight: 600 }}>
                  {formatCurrency(monthlyPreview, currency)} / mo
                </div>
              </div>
              <div>
                <div className="mandate-meta-label">YEARLY PROJECTION</div>
                <div className="num" style={{ fontWeight: 600 }}>
                  {formatCurrency(yearlyPreview, currency)} / yr
                </div>
              </div>
              <div>
                <div className="mandate-meta-label">NEXT DEBIT DATE</div>
                <div>{formatDateDisplay(nextPaymentDate)}</div>
              </div>
              <div>
                <div className="mandate-meta-label">ALERT ENGINE</div>
                <div className="inline-icon-label">
                  <ShieldCheck size={13} className="text-mist" /> 9:00 AM IST
                </div>
              </div>
            </div>
          </div>

          <div className="card">
            <div className="card-header-row" style={{ marginBottom: "0.75rem" }}>
              <div>
                <h3 className="card-title inline-icon-label">
                  <BellRing size={16} className="text-accent" />
                  <span>Auto-Generated Reminders</span>
                </h3>
                <p className="card-subtitle">
                  ReminderService skips past dates &amp; follows your Settings intervals
                </p>
              </div>
            </div>

            <div className="timeline-list">
              {reminderMilestones.map((m) => (
                <div className="timeline-item" key={m.daysBefore}>
                  <div>
                    <div className="merchant-name">{m.label}</div>
                    <div className="merchant-sub">{formatDateDisplay(m.dateIso)}</div>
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
