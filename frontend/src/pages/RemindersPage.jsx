import React, { useCallback, useEffect, useMemo, useState } from "react";
import { BellOff, BellRing, CheckCircle2, Clock, Search, XCircle } from "lucide-react";
import { api } from "../api/apiClient";
import StatusBadge from "../components/StatusBadge";
import { formatDateDisplay, formatINR } from "../utils/formatters";

export default function RemindersPage({ onSessionExpired, showToast }) {
  const [reminders, setReminders] = useState([]);
  const [loading, setLoading] = useState(true);
  const [statusFilter, setStatusFilter] = useState("PENDING");
  const [searchQuery, setSearchQuery] = useState("");
  const [busyId, setBusyId] = useState(null);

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

  const handleCancelReminder = async (rem) => {
    setBusyId(rem.id);
    try {
      await api.cancelReminder(rem.id);
      showToast(`Reminder for ${rem.merchantName} cancelled.`, "info");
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
          <h1 className="page-title">Payment Reminders</h1>
          <p className="page-subtitle">
            Automated pre-debit alerts scheduled 7 days, 1 day, and on payment day.
          </p>
        </div>
      </div>

      {/* Scheduler Rule Explainer */}
      <div className="alert-banner alert-info" style={{ marginBottom: "1.15rem" }}>
        <Clock size={18} style={{ flexShrink: 0, marginTop: "1px" }} />
        <div>
          <strong>Daily 9:00 AM IST Scheduler (`Asia/Kolkata`):</strong> Due{" "}
          <code>PENDING</code> reminders automatically move to <code>SENT</code> if the mandate is{" "}
          <code>ACTIVE</code>, or <code>CANCELLED</code> if the mandate was paused or cancelled.
          You can also manually dispatch or dismiss pending alerts below.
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
          <Search size={16} color="#555B6E" />
          <input
            type="text"
            placeholder="Filter by merchant name..."
            value={searchQuery}
            onChange={(e) => setSearchQuery(e.target.value)}
          />
        </div>
      </div>

      <div className="card" style={{ padding: 0, overflow: "hidden" }}>
        {loading ? (
          <div style={{ padding: "3rem", textAlign: "center" }}>
            <div className="spinner" style={{ margin: "0 auto 0.75rem" }} />
            <div>Loading reminder alerts...</div>
          </div>
        ) : filteredReminders.length === 0 ? (
          <div className="empty-state">
            <div className="empty-icon">
              <BellOff size={24} />
            </div>
            <h3 style={{ margin: "0 0 0.35rem", color: "#3d4354" }}>No Reminders Found</h3>
            <p style={{ margin: 0, fontSize: "0.9rem" }}>
              {statusFilter === "PENDING"
                ? "No pending reminders scheduled right now. Active mandates automatically generate 7d, 1d, and due-day alerts."
                : "No reminders match the selected filter."}
            </p>
          </div>
        ) : (
          <div className="table-wrap">
            <table className="data-table">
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
                  return (
                    <tr key={rem.id}>
                      <td>
                        <div className="merchant-name">{rem.merchantName || "—"}</div>
                        <div className="merchant-sub">Mandate #{rem.autopayId}</div>
                      </td>
                      <td className="num" style={{ fontWeight: 700 }}>
                        {formatINR(rem.amount)}
                      </td>
                      <td>{formatDateDisplay(rem.reminderDate)}</td>
                      <td>
                        <span style={{ display: "inline-flex", alignItems: "center", gap: "0.35rem" }}>
                          <BellRing size={13} color="#89B0AE" />
                          {rem.daysBefore === 0
                            ? "Payment Day"
                            : `${rem.daysBefore} day(s) before`}
                        </span>
                      </td>
                      <td>
                        <StatusBadge status={rem.reminderStatus} />
                      </td>
                      <td>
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
                              onClick={() => handleCancelReminder(rem)}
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
    </div>
  );
}
