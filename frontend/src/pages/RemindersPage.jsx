import React, { useCallback, useEffect, useMemo, useState } from "react";
import { Link } from "react-router-dom";
import {
  Bell,
  BellOff,
  BellRing,
  CheckCheck,
  CheckCircle2,
  Clock,
  Eye,
  EyeOff,
  Search,
  Settings,
  XCircle,
} from "lucide-react";
import { api } from "../api/apiClient";
import StatusBadge from "../components/StatusBadge";
import { formatCurrency, formatDateDisplay } from "../utils/formatters";

export default function RemindersPage({ onSessionExpired, showToast, embedded = false }) {
  const [reminders, setReminders] = useState([]);
  const [notifications, setNotifications] = useState([]);
  const [loading, setLoading] = useState(true);
  const [statusFilter, setStatusFilter] = useState("PENDING");
  const [searchQuery, setSearchQuery] = useState("");
  const [busyId, setBusyId] = useState(null);

  const loadReminders = useCallback(async () => {
    setLoading(true);
    try {
      const [remData, notifData] = await Promise.all([
        api.getReminders(),
        api.getNotifications ? api.getNotifications(false).catch(() => []) : Promise.resolve([]),
      ]);
      setReminders(Array.isArray(remData) ? remData : []);
      setNotifications(Array.isArray(notifData) ? notifData : []);
    } catch (err) {
      if (err.status === 401) return onSessionExpired();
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
      DUE_TODAY: reminders.filter((r) => r.dueToday).length,
      OVERDUE: reminders.filter((r) => r.overdue).length,
      SNOOZED: reminders.filter((r) => r.reminderStatus === "SNOOZED").length,
      SENT: reminders.filter((r) => r.reminderStatus === "SENT").length,
      CLOSED: reminders.filter((r) => r.reminderStatus === "CANCELLED" || r.reminderStatus === "DISMISSED").length,
      ALL: reminders.length,
    }),
    [reminders]
  );

  const filteredReminders = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    return reminders.filter((rem) => {
      const matchesStatus =
        statusFilter === "ALL" ||
        (statusFilter === "DUE_TODAY" && rem.dueToday) ||
        (statusFilter === "OVERDUE" && rem.overdue) ||
        (statusFilter === "CLOSED" && (rem.reminderStatus === "CANCELLED" || rem.reminderStatus === "DISMISSED")) ||
        rem.reminderStatus === statusFilter;
      const matchesSearch = !q || (rem.merchantName || "").toLowerCase().includes(q);
      return matchesStatus && matchesSearch;
    });
  }, [reminders, statusFilter, searchQuery]);

  const runAction = async (id, fn, msg) => {
    setBusyId(id);
    try {
      await fn();
      showToast(msg, "success");
      await loadReminders();
    } catch (err) {
      if (err.status === 401) return onSessionExpired();
      showToast(err.message || "Action failed", "error");
    } finally {
      setBusyId(null);
    }
  };

  const unreadNotifs = notifications.filter((n) => !n.isRead).length;

  return (
    <div className="section-fade-in">
      {!embedded ? (
        <div className="page-header">
          <div>
            <div className="page-eyebrow">Alert Schedule &amp; Inbox</div>
            <h1 className="page-title">Payment Reminders</h1>
            <p className="page-subtitle">
              Automated pre-debit alerts, overdue notifications, snoozing, and read/unread tracking.
            </p>
          </div>
          <div className="header-actions">
            <Link to="/settings" className="btn btn-secondary btn-pill">
              <Settings size={15} /> Preferences
            </Link>
          </div>
        </div>
      ) : (
        <div className="embedded-toolbar">
          <div className="fs-sm text-secondary">
            Upcoming, due-today, overdue, and snoozed renewal reminders.
          </div>
          <Link to="/settings" className="btn btn-secondary btn-pill btn-sm">
            <Settings size={14} /> Alert Preferences
          </Link>
        </div>
      )}

      <div className="alert-banner alert-info" style={{ marginBottom: "1.15rem" }}>
        <Clock size={18} style={{ flexShrink: 0, marginTop: "1px" }} />
        <div>
          <strong>Daily 9:00 AM IST Scheduler (<code>Asia/Kolkata</code>):</strong> Due{" "}
          <code>PENDING</code> reminders automatically move to <code>SENT</code> and generate persistent in-app notifications. Sending a reminder never advances a subscription&apos;s billing date.
        </div>
      </div>

      {/* Persistent In-App Notifications Inbox */}
      {notifications.length > 0 && (
        <div className="card" style={{ marginBottom: "1.25rem" }}>
          <div className="card-header-row">
            <div>
              <h3 className="card-title inline-icon-label">
                <Bell size={16} className="text-accent" />
                <span>In-App Notifications ({unreadNotifs} unread)</span>
              </h3>
            </div>
            {unreadNotifs > 0 && (
              <button
                type="button"
                className="btn btn-sm btn-secondary"
                onClick={() => runAction("all", () => api.markAllNotificationsRead(), "All notifications marked read.")}
              >
                <CheckCheck size={14} /> Mark All Read
              </button>
            )}
          </div>
          <div className="timeline-list">
            {notifications.slice(0, 8).map((n) => (
              <div
                className="timeline-item"
                key={n.id}
                style={{ opacity: n.isRead ? 0.72 : 1 }}
              >
                <div>
                  <div className="merchant-name" style={{ display: "flex", alignItems: "center", gap: "0.5rem" }}>
                    {!n.isRead && (
                      <span style={{ width: 8, height: 8, borderRadius: "50%", background: "var(--brand-accent)" }} />
                    )}
                    <span>{n.title}</span>
                  </div>
                  <div className="merchant-sub">{n.message}</div>
                </div>
                <div className="action-row">
                  {!n.isRead && (
                    <button
                      type="button"
                      className="btn btn-sm btn-secondary"
                      onClick={() => runAction(`n-${n.id}`, () => api.markNotificationRead(n.id), "Notification marked read.")}
                    >
                      <Eye size={13} /> Read
                    </button>
                  )}
                  <button
                    type="button"
                    className="btn btn-sm btn-ghost"
                    onClick={() => runAction(`nd-${n.id}`, () => api.dismissNotification(n.id), "Notification dismissed.")}
                  >
                    Dismiss
                  </button>
                </div>
              </div>
            ))}
          </div>
        </div>
      )}

      {/* Reminder Tabs + Search */}
      <div className="toolbar">
        <div className="tab-group" style={{ flexWrap: "wrap" }}>
          {[
            { key: "PENDING", label: "Upcoming" },
            { key: "DUE_TODAY", label: "Due Today" },
            { key: "OVERDUE", label: "Overdue" },
            { key: "SNOOZED", label: "Snoozed" },
            { key: "SENT", label: "Sent" },
            { key: "CLOSED", label: "Closed" },
            { key: "ALL", label: "All" },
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
          <Search size={16} />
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
          <div className="card-loading"><div className="spinner" /><div>Loading reminder alerts...</div></div>
        ) : filteredReminders.length === 0 ? (
          <div className="empty-state">
            <div className="empty-icon"><BellOff size={24} /></div>
            <h3>No Reminders Found</h3>
            <p style={{ margin: 0, fontSize: "0.9rem" }}>No reminders match the selected filter.</p>
          </div>
        ) : (
          <div className="table-wrap">
            <table className="data-table">
              <thead>
                <tr>
                  <th>Merchant</th>
                  <th>Amount</th>
                  <th>Reminder Date</th>
                  <th>Timing</th>
                  <th>Status</th>
                  <th>Actions</th>
                </tr>
              </thead>
              <tbody>
                {filteredReminders.map((rem) => {
                  const isBusy = busyId === rem.id;
                  const canAct = rem.reminderStatus === "PENDING" || rem.reminderStatus === "SNOOZED";
                  return (
                    <tr key={rem.id} style={{ opacity: rem.isRead ? 0.85 : 1 }}>
                      <td>
                        <div className="merchant-name">{rem.merchantName || "—"}</div>
                        <div className="merchant-sub">Mandate #{rem.autopayId}</div>
                      </td>
                      <td className="num fw-700">{formatCurrency(rem.amount, rem.currency)}</td>
                      <td>
                        <div>{formatDateDisplay(rem.reminderDate)}</div>
                        {rem.snoozedUntil && (
                          <div className="merchant-sub">Snoozed until {formatDateDisplay(rem.snoozedUntil)}</div>
                        )}
                      </td>
                      <td>
                        <span className="inline-icon-label">
                          <BellRing size={13} className="text-accent" />
                          {rem.daysBefore === 0 ? "Payment Day" : `${rem.daysBefore} day(s) before`}
                        </span>
                      </td>
                      <td>
                        <StatusBadge
                          status={rem.overdue ? "OVERDUE" : rem.dueToday ? "WARNING" : rem.reminderStatus}
                          label={rem.overdue ? "OVERDUE" : rem.dueToday ? "DUE TODAY" : rem.reminderStatus}
                        />
                      </td>
                      <td>
                        <div className="action-row">
                          {canAct && (
                            <>
                              <button
                                type="button"
                                className="btn btn-sm btn-success-soft"
                                onClick={() => runAction(rem.id, () => api.markReminderSent(rem.id), `Reminder for ${rem.merchantName} marked as SENT.`)}
                                disabled={isBusy}
                              >
                                <CheckCircle2 size={13} /> Mark Sent
                              </button>
                              <button
                                type="button"
                                className="btn btn-sm btn-amber-soft"
                                onClick={() => runAction(rem.id, () => api.snoozeReminder(rem.id, { snoozeDays: 1 }), "Reminder snoozed by 1 day.")}
                                disabled={isBusy}
                              >
                                <Clock size={13} /> Snooze 1d
                              </button>
                              <button
                                type="button"
                                className="btn btn-sm btn-danger-soft"
                                onClick={() => runAction(rem.id, () => api.cancelReminder(rem.id), `Reminder for ${rem.merchantName} cancelled.`)}
                                disabled={isBusy}
                              >
                                <XCircle size={13} /> Cancel
                              </button>
                            </>
                          )}
                          <button
                            type="button"
                            className="btn btn-sm btn-ghost"
                            disabled={isBusy}
                            title={rem.isRead ? "Mark unread" : "Mark read"}
                            onClick={() =>
                              runAction(
                                rem.id,
                                () => (rem.isRead ? api.markReminderUnread(rem.id) : api.markReminderRead(rem.id)),
                                rem.isRead ? "Marked unread." : "Marked read."
                              )
                            }
                          >
                            {rem.isRead ? <EyeOff size={13} /> : <Eye size={13} />}
                          </button>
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
    </div>
  );
}
