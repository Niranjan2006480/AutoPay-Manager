import React, { useCallback, useEffect, useState } from "react";
import { Link, useNavigate, useParams } from "react-router-dom";
import {
  AlertTriangle,
  ArrowLeft,
  CalendarClock,
  Edit3,
  History,
  Pause,
  Play,
  SkipForward,
  Trash2,
  TrendingDown,
  TrendingUp,
} from "lucide-react";
import { api } from "../api/apiClient";
import Modal from "../components/Modal";
import PaymentMethodBadge from "../components/PaymentMethodBadge";
import StatusBadge from "../components/StatusBadge";
import { formatCurrency, formatCycleLabel, formatDateDisplay } from "../utils/formatters";

export default function SubscriptionDetailsPage({ onSessionExpired, showToast }) {
  const { id } = useParams();
  const navigate = useNavigate();

  const [autopay, setAutopay] = useState(null);
  const [priceHistory, setPriceHistory] = useState([]);
  const [transactions, setTransactions] = useState([]);
  const [reminders, setReminders] = useState([]);
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [cancelOpen, setCancelOpen] = useState(false);

  const loadAll = useCallback(async () => {
    setLoading(true);
    try {
      const [ap, ph, tx, rem] = await Promise.all([
        api.getAutopayById(id),
        api.getPriceHistoryByAutopay(id),
        api.getTransactionsByAutopay(id),
        api.getRemindersByAutopay(id),
      ]);
      setAutopay(ap);
      setPriceHistory(Array.isArray(ph) ? ph : []);
      setTransactions(Array.isArray(tx) ? tx : []);
      setReminders(Array.isArray(rem) ? rem : []);
    } catch (err) {
      if (err.status === 401) return onSessionExpired();
      showToast(err.message || "Could not load subscription details", "error");
    } finally {
      setLoading(false);
    }
  }, [id, onSessionExpired, showToast]);

  useEffect(() => {
    loadAll();
  }, [loadAll]);

  const handleAction = async (fn, successMsg) => {
    setBusy(true);
    try {
      await fn();
      showToast(successMsg, "success");
      await loadAll();
    } catch (err) {
      if (err.status === 401) return onSessionExpired();
      showToast(err.message || "Action failed", "error");
    } finally {
      setBusy(false);
    }
  };

  if (loading) {
    return (
      <div className="card card-loading">
        <div className="spinner" />
        <div>Loading subscription details...</div>
      </div>
    );
  }

  if (!autopay) {
    return (
      <div className="card">
        <div className="alert-banner alert-error">
          <AlertTriangle size={18} />
          <span>Subscription not found.</span>
        </div>
        <Link to="/autopays" className="btn btn-secondary">
          <ArrowLeft size={15} /> Back to Subscriptions
        </Link>
      </div>
    );
  }

  return (
    <div>
      <div className="page-header">
        <div>
          <div className="page-eyebrow">
            <Link to="/autopays" style={{ color: "inherit", textDecoration: "none", display: "inline-flex", alignItems: "center", gap: "0.3rem" }}>
              <ArrowLeft size={13} /> Subscriptions
            </Link>
            <span>/ #{autopay.id}</span>
          </div>
          <h1 className="page-title" style={{ display: "flex", alignItems: "center", gap: "0.75rem", flexWrap: "wrap" }}>
            {autopay.merchantName}
            <StatusBadge status={autopay.overdue ? "OVERDUE" : autopay.status} />
          </h1>
          <p className="page-subtitle">
            {autopay.description || `${autopay.category || "Other"} recurring subscription`}
          </p>
        </div>

        <div className="header-actions">
          {autopay.status === "ACTIVE" && (
            <>
              <button
                type="button"
                className="btn btn-secondary"
                disabled={busy}
                onClick={() =>
                  handleAction(
                    () => api.advanceAutopayCycle(autopay.id, true),
                    "Billing date advanced to the next upcoming cycle."
                  )
                }
              >
                <SkipForward size={15} />
                <span>Advance Cycle</span>
              </button>
              <button
                type="button"
                className="btn btn-amber-soft"
                disabled={busy}
                onClick={() =>
                  handleAction(() => api.pauseAutopay(autopay.id), "Subscription paused.")
                }
              >
                <Pause size={15} /> Pause
              </button>
            </>
          )}
          {autopay.status === "PAUSED" && (
            <button
              type="button"
              className="btn btn-success-soft"
              disabled={busy}
              onClick={() =>
                handleAction(() => api.resumeAutopay(autopay.id), "Subscription resumed.")
              }
            >
              <Play size={15} /> Resume
            </button>
          )}
          {autopay.status !== "CANCELLED" && (
            <>
              <Link to={`/autopays/${autopay.id}/edit`} className="btn btn-secondary">
                <Edit3 size={15} /> Edit
              </Link>
              <button
                type="button"
                className="btn btn-danger-soft"
                disabled={busy}
                onClick={() => setCancelOpen(true)}
              >
                <Trash2 size={15} /> Cancel
              </button>
            </>
          )}
        </div>
      </div>

      {/* Overview Cards */}
      <div className="bento-top-grid" style={{ marginBottom: "1.25rem" }}>
        <div className="kpi-card kpi-card-hero">
          <div className="kpi-hero-body">
            <div className="kpi-label">Billing Amount</div>
            <div className="kpi-value num">{formatCurrency(autopay.amount, autopay.currency)}</div>
            <div className="kpi-foot">
              {formatCycleLabel(autopay.billingCycle, autopay.customIntervalDays)} · Monthly eq.{" "}
              {formatCurrency(autopay.monthlyEquivalent, autopay.currency)} · Yearly{" "}
              {formatCurrency(autopay.yearlyEquivalent, autopay.currency)}
            </div>
          </div>
        </div>

        <div className="kpi-card">
          <div className="kpi-top">
            <span className="kpi-label">Next Billing Date</span>
            <span className="kpi-icon kpi-icon-teal"><CalendarClock size={18} /></span>
          </div>
          <div className="kpi-value" style={{ fontSize: "1.45rem" }}>
            {formatDateDisplay(autopay.nextPaymentDate)}
          </div>
          <div className="kpi-foot">
            Start: {formatDateDisplay(autopay.startDate)} · Last paid: {formatDateDisplay(autopay.lastPaymentDate)}
          </div>
        </div>

        <div className="kpi-card">
          <div className="kpi-top">
            <span className="kpi-label">Category &amp; Payment Method</span>
          </div>
          <div style={{ margin: "0.4rem 0 0.5rem", fontWeight: 700, fontSize: "1.1rem" }}>
            {autopay.category || "Other"}
          </div>
          <PaymentMethodBadge method={autopay.paymentMethod} />
        </div>
      </div>

      {autopay.notes && (
        <div className="card" style={{ marginBottom: "1.25rem", padding: "1rem 1.25rem" }}>
          <div className="fs-xs text-secondary fw-700" style={{ marginBottom: "0.25rem" }}>NOTES</div>
          <div className="fs-md">{autopay.notes}</div>
        </div>
      )}

      {/* Price History Timeline */}
      <div className="card" style={{ marginBottom: "1.25rem" }}>
        <div className="card-header-row">
          <div>
            <h3 className="card-title inline-icon-label">
              <History size={17} className="text-accent" />
              <span>Price History Timeline</span>
            </h3>
            <p className="card-subtitle">Recorded whenever the subscription amount is updated (never fabricated)</p>
          </div>
        </div>
        {priceHistory.length === 0 ? (
          <div className="empty-state" style={{ padding: "1.4rem" }}>
            No price changes recorded for this subscription yet.
          </div>
        ) : (
          <div className="timeline-list">
            {priceHistory.map((h) => {
              const increased = Number(h.difference) > 0;
              return (
                <div className="timeline-item" key={h.id}>
                  <div>
                    <div className="merchant-name inline-icon-label">
                      {increased ? (
                        <TrendingUp size={15} className="text-error" />
                      ) : (
                        <TrendingDown size={15} className="text-success" />
                      )}
                      <span className="num">
                        {formatCurrency(h.previousAmount, h.currency)} → {formatCurrency(h.newAmount, h.currency)}
                      </span>
                    </div>
                    <div className="merchant-sub">
                      Effective {formatDateDisplay(h.effectiveDate)} · Source: {h.changeSource}
                    </div>
                  </div>
                  <div style={{ textAlign: "right" }}>
                    <span className={`badge ${increased ? "badge-danger" : "badge-success"} num`}>
                      {increased ? "+" : ""}{h.percentageChange}%
                    </span>
                    <div className="merchant-sub num" style={{ marginTop: "0.2rem" }}>
                      {increased ? "+" : ""}{formatCurrency(h.estimatedAnnualImpact, h.currency)}/yr impact
                    </div>
                  </div>
                </div>
              );
            })}
          </div>
        )}
      </div>

      <div className="two-col">
        <div className="card card-flush">
          <div style={{ padding: "1.2rem 1.2rem 0.5rem" }}>
            <h3 className="card-title">Linked Transactions ({transactions.length})</h3>
          </div>
          {transactions.length === 0 ? (
            <div className="empty-state" style={{ padding: "1.4rem" }}>No transactions recorded yet.</div>
          ) : (
            <div className="table-wrap">
              <table className="data-table">
                <thead>
                  <tr>
                    <th>Reference</th>
                    <th>Amount</th>
                    <th>Date</th>
                    <th>Status</th>
                  </tr>
                </thead>
                <tbody>
                  {transactions.map((tx) => (
                    <tr key={tx.id}>
                      <td className="mono fs-sm">{tx.transactionReference}</td>
                      <td className="num fw-700">{formatCurrency(tx.amount, tx.currency)}</td>
                      <td>{formatDateDisplay(tx.transactionDate)}</td>
                      <td><StatusBadge status={tx.transactionStatus} /></td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>

        <div className="card card-flush">
          <div style={{ padding: "1.2rem 1.2rem 0.5rem" }}>
            <h3 className="card-title">Linked Reminders ({reminders.length})</h3>
          </div>
          {reminders.length === 0 ? (
            <div className="empty-state" style={{ padding: "1.4rem" }}>No reminders scheduled.</div>
          ) : (
            <div className="table-wrap">
              <table className="data-table">
                <thead>
                  <tr>
                    <th>Date</th>
                    <th>Lead Time</th>
                    <th>Status</th>
                  </tr>
                </thead>
                <tbody>
                  {reminders.map((r) => (
                    <tr key={r.id}>
                      <td>{formatDateDisplay(r.reminderDate)}</td>
                      <td>{r.daysBefore === 0 ? "Payment Day" : `${r.daysBefore}d before`}</td>
                      <td><StatusBadge status={r.reminderStatus} /></td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>
      </div>

      <Modal
        isOpen={cancelOpen}
        onClose={() => setCancelOpen(false)}
        title="Cancel Subscription Permanently?"
        subtitle={autopay.merchantName}
        width="460px"
      >
        <p className="text-secondary fs-md" style={{ margin: "0 0 1rem" }}>
          This permanently marks <strong>{autopay.merchantName}</strong> as CANCELLED in AutoPay-Manager and cancels pending reminders while preserving history.
          Note: Remember to cancel the mandate directly with the merchant or your bank/UPI app.
        </p>
        <div className="modal-actions">
          <button type="button" className="btn btn-secondary" onClick={() => setCancelOpen(false)}>Keep</button>
          <button
            type="button"
            className="btn btn-danger"
            disabled={busy}
            onClick={async () => {
              await handleAction(() => api.cancelAutopay(autopay.id), "Subscription cancelled.");
              setCancelOpen(false);
              navigate("/autopays");
            }}
          >
            Yes, Cancel Permanently
          </button>
        </div>
      </Modal>
    </div>
  );
}
