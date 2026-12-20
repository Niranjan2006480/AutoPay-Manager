import React, { useCallback, useEffect, useMemo, useState } from "react";
import {
  AlertTriangle,
  BellOff,
  BellRing,
  CheckCircle2,
  Clock,
  Search,
  XCircle,
} from "lucide-react";
import { api } from "../api/apiClient";
import EmptyState from "../components/EmptyState";
import Modal from "../components/Modal";
import StatusBadge from "../components/StatusBadge";
import { formatDateDisplay, formatDueBadge, formatINR } from "../utils/formatters";

export default function RemindersPage({ onSessionExpired, showToast }) {
  const [reminders, setReminders] = useState([]);
  const [loading, setLoading] = useState(true);
  const [statusFilter, setStatusFilter] = useState("PENDING");
  const [searchQuery, setSearchQuery] = useState("");
  const [busyId, setBusyId] = useState(null);
  const [cancellingReminder, setCancellingReminder] = useState(null);

  const loadReminders = useCallback(async () => {
    setLoading(true);
    try {
      const data = await api.getReminders();
      setReminders(data || []);
    } catch (err) {
      if (err.status === 401) {
        onSessionExpired();
        return;
      }
      showToast(err.message || "Could not load payment reminders", "error");
    } finally {
      setLoading(false);
    }
  }, [onSessionExpired, showToast]);

  useEffect(() => {
    loadReminders();
  }, [loadReminders]);

  const counts = useMemo(
    () => ({
      PENDING: reminders.filter((r) => r.reminderStatus === "PENDING").length,
      SENT: reminders.filter((r) => r.reminderStatus === "SENT").length,
      CANCELLED: reminders.filter((r) => r.reminderStatus === "CANCELLED").length,
      ALL: reminders.length,
    }),
    [reminders]
  );

  const pendingAlertAmount = useMemo(() => {
    return reminders
      .filter((r) => r.reminderStatus === "PENDING")
      .reduce((sum, r) => sum + Number(r.amount || 0), 0);
  }, [reminders]);

  const filteredReminders = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    return reminders.filter((rem) => {
      const matchesStatus =
        statusFilter === "ALL" || rem.reminderStatus === statusFilter;
      const matchesSearch =
        !q || (rem.merchantName || "").toLowerCase().includes(q);
      return matchesStatus && matchesSearch;
    });
  }, [reminders, statusFilter, searchQuery]);

  const handleMarkSent = async (rem) => {
    setBusyId(rem.id);
    try {
      await api.markReminderSent(rem.id);
      showToast(`Reminder for ${rem.merchantName} marked as SENT.`, "success");
      await loadReminders();
    } catch (err) {
      if (err.status === 401) return onSessionExpired();
      showToast(err.message || "Could not mark reminder as sent", "error");
    } finally {
      setBusyId(null);
    }
  };

  const handleConfirmCancelReminder = async () => {
    if (!cancellingReminder) return;
    setBusyId(cancellingReminder.id);
    try {
      await api.cancelReminder(cancellingReminder.id);
      showToast(`Reminder for ${cancellingReminder.merchantName} cancelled.`, "info");
      setCancellingReminder(null);
      await loadReminders();
    } catch (err) {
      if (err.status === 401) return onSessionExpired();
      showToast(err.message || "Could not cancel reminder", "error");
    } finally {
      setBusyId(null);
    }
  };

  return (
    <div>
      <div className="page-header">
        <div>
          <div className="page-eyebrow">Alert Schedule</div>
          <h1 className="page-title">Payment Reminders</h1>
          <p className="page-subtitle">
            Automated pre-debit alerts scheduled 7 days before, 1 day before, and on payment day.
          </p>
        </div>
      </div>

      {/* Summary KPI Cards */}
      <div className="kpi-grid">
        <div className="kpi-card kpi-card-hero">
          <div className="kpi-top">
            <span className="kpi-label">Upcoming Alerts</span>
            <span className="kpi-icon">
              <BellRing size={18} />
            </span>
          </div>
          <div className="kpi-value num">{counts.PENDING}</div>
          <div className="kpi-foot num">
            {counts.PENDING > 0
              ? `Covering ${formatINR(pendingAlertAmount)} in scheduled debits`
              : "No pending reminders queued"}
          </div>
        </div>

        <div className="kpi-card">
          <div className="kpi-top">
            <span className="kpi-label">Processed / Sent</span>
            <span className="kpi-icon kpi-icon-mint">
              <CheckCircle2 size={18} />
            </span>
          </div>
          <div className="kpi-value num">{counts.SENT}</div>
          <div className="kpi-foot">Dispatched automatically or marked sent</div>
        </div>

        <div className="kpi-card">
          <div className="kpi-top">
            <span className="kpi-label">Cancelled / Suspended</span>
            <span className="kpi-icon kpi-icon-slate">
              <XCircle size={18} />
            </span>
          </div>
          <div className="kpi-value num">{counts.CANCELLED}</div>
          <div className="kpi-foot">Dismissed or paused mandate alerts</div>
        </div>
      </div>

      {/* Scheduler Rule Explainer */}
      <div className="alert-banner alert-info" style={{ marginBottom: "1.15rem" }}>
        <Clock size={18} style={{ flexShrink: 0, marginTop: "1px" }} />
        <div>
          <strong>Automated Daily Dispatch (9:00 AM IST):</strong> Pending reminders due today or
          earlier are sent automatically for active mandates and skipped if the mandate was paused or
          cancelled. You can also mark alerts as sent or cancel them manually below.
        </div>
      </div>

      {/* Tabs + Search */}
      <div className="toolbar">
        <div className="tab-group">
          {[
            { key: "PENDING", label: "Upcoming" },
            { key: "SENT", label: "Processed / Sent" },
            { key: "CANCELLED", label: "Cancelled" },
            { key: "ALL", label: "All Reminders" },
          ].map((tab) => (
            <button
              key={tab.key}
              type="button"
              className={`tab-btn ${statusFilter === tab.key ? "tab-btn-active" : ""}`}
              onClick={() => setStatusFilter(tab.key)}
            >
              <span>{tab.label}</span>
              <span className="tab-count num">{counts[tab.key]}</span>
            </button>
          ))}
        </div>

        <div className="search-box">
<<<<<<< HEAD
          <Search size={16} />
=======
          <Search size={16} color="#64748B" />
>>>>>>> 32c9b694860aa3acaa5af55e240ea7cdcc8fe806
          <input
            type="text"
            placeholder="Filter by merchant name..."
            value={searchQuery}
            onChange={(e) => setSearchQuery(e.target.value)}
          />
        </div>
      </div>

      <div className="card card-flush">
        {loading ? (
<<<<<<< HEAD
          <div className="card-loading">
            <div className="spinner" />
            <div>Loading reminder alerts...</div>
          </div>
        ) : filteredReminders.length === 0 ? (
          <div className="empty-state">
            <div className="empty-icon">
              <BellOff size={24} />
            </div>
            <h3>No Reminders Found</h3>
            <p style={{ margin: 0, fontSize: "0.9rem" }}>
              {statusFilter === "PENDING"
                ? "No pending reminders scheduled right now. Active mandates automatically generate 7d, 1d, and due-day alerts."
                : "No reminders match the selected filter."}
            </p>
          </div>
=======
          <div className="loading-card">
            <div className="spinner" style={{ margin: "0 auto 0.75rem" }} />
            <div>Loading reminder alerts...</div>
          </div>
        ) : filteredReminders.length === 0 ? (
          <EmptyState
            icon={BellOff}
            title="No Reminders Found"
            description={
              statusFilter === "PENDING"
                ? "No pending reminders scheduled right now. Active mandates automatically generate 7-day, 1-day, and due-day alerts."
                : "No reminders match the selected filter or search query."
            }
          />
>>>>>>> 32c9b694860aa3acaa5af55e240ea7cdcc8fe806
        ) : (
          <div className="table-wrap">
            <table className="data-table responsive-table">
              <thead>
                <tr>
                  <th>Merchant</th>
                  <th>Amount (₹)</th>
                  <th>Reminder Date</th>
                  <th>Timing Rule</th>
                  <th>Status</th>
                  <th>Actions</th>
                </tr>
              </thead>
              <tbody>
                {filteredReminders.map((rem) => {
                  const isBusy = busyId === rem.id;
                  const dueInfo =
                    rem.reminderStatus === "PENDING" ? formatDueBadge(rem.reminderDate) : null;

                  return (
                    <tr key={rem.id}>
                      <td className="td-primary">
                        <div className="merchant-name">{rem.merchantName || "—"}</div>
                        <div className="merchant-sub">Mandate #{rem.autopayId}</div>
                      </td>
                      <td data-label="Amount" className="num" style={{ fontWeight: 700 }}>
                        {formatINR(rem.amount)}
                      </td>
<<<<<<< HEAD
                      <td>{formatDateDisplay(rem.reminderDate)}</td>
                      <td>
                        <span className="inline-icon-label">
                          <BellRing size={13} className="text-accent" />
=======
                      <td data-label="Reminder Date">
                        <div style={{ fontWeight: 500 }}>{formatDateDisplay(rem.reminderDate)}</div>
                        {dueInfo && (
                          <span
                            className={`badge badge-${dueInfo.tone}`}
                            style={{ marginTop: "0.2rem" }}
                          >
                            {dueInfo.label}
                          </span>
                        )}
                      </td>
                      <td data-label="Timing Rule">
                        <span style={{ display: "inline-flex", alignItems: "center", gap: "0.35rem" }}>
                          <BellRing size={13} color="#0F766E" />
>>>>>>> 32c9b694860aa3acaa5af55e240ea7cdcc8fe806
                          {rem.daysBefore === 0
                            ? "Payment Day"
                            : `${rem.daysBefore} day(s) before`}
                        </span>
                      </td>
                      <td data-label="Status">
                        <StatusBadge status={rem.reminderStatus} />
                      </td>
                      <td className="td-actions">
                        {rem.reminderStatus === "PENDING" ? (
                          <div className="action-row">
                            <button
                              type="button"
                              className="btn btn-sm btn-success-soft"
                              onClick={() => handleMarkSent(rem)}
                              disabled={isBusy}
                            >
                              <CheckCircle2 size={13} />
                              <span>Mark Sent</span>
                            </button>
                            <button
                              type="button"
                              className="btn btn-sm btn-danger-soft"
                              onClick={() => setCancellingReminder(rem)}
                              disabled={isBusy}
                            >
                              <XCircle size={13} />
                              <span>Cancel</span>
                            </button>
                          </div>
                        ) : (
                          <span className="merchant-sub" style={{ fontStyle: "italic" }}>
                            History preserved
                          </span>
                        )}
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}
      </div>

      {/* Cancel Reminder Confirmation Dialog */}
      <Modal
        isOpen={Boolean(cancellingReminder)}
        onClose={() => setCancellingReminder(null)}
        title="Cancel Payment Reminder?"
        subtitle={cancellingReminder?.merchantName}
        width="440px"
      >
        <p style={{ margin: "0 0 1rem", color: "var(--text-secondary)", lineHeight: 1.55, fontSize: "0.91rem" }}>
          Are you sure you want to cancel the reminder scheduled for{" "}
          <strong>{formatDateDisplay(cancellingReminder?.reminderDate)}</strong> (
          <strong className="num">{formatINR(cancellingReminder?.amount)}</strong>)?
        </p>
        <div className="alert-banner alert-info" style={{ marginBottom: 0 }}>
          <AlertTriangle size={18} style={{ flexShrink: 0 }} />
          <span>
            This only dismisses this specific alert; your underlying autopay mandate remains active.
          </span>
        </div>
        <div className="modal-actions">
          <button
            type="button"
            className="btn btn-secondary"
            onClick={() => setCancellingReminder(null)}
          >
            Keep Reminder
          </button>
          <button
            type="button"
            className="btn btn-danger"
            onClick={handleConfirmCancelReminder}
            disabled={busyId === cancellingReminder?.id}
          >
            <XCircle size={15} />
            <span>
              {busyId === cancellingReminder?.id ? "Cancelling..." : "Yes, Cancel Reminder"}
            </span>
          </button>
        </div>
      </Modal>
    </div>
  );
}
