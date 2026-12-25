import React, { useCallback, useEffect, useMemo, useState } from "react";
import { Link } from "react-router-dom";
import { CalendarDays, ChevronLeft, ChevronRight } from "lucide-react";
import { api } from "../api/apiClient";
import StatusBadge from "../components/StatusBadge";
import { formatCurrency, formatDateDisplay } from "../utils/formatters";

const WEEKDAYS = ["Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"];

export default function CalendarPage({ onSessionExpired, showToast, embedded = false }) {
  const now = new Date();
  const [year, setYear] = useState(now.getFullYear());
  const [month, setMonth] = useState(now.getMonth() + 1); // 1-12
  const [events, setEvents] = useState([]);
  const [loading, setLoading] = useState(true);
  const [selectedDate, setSelectedDate] = useState(null);

  const loadEvents = useCallback(async () => {
    setLoading(true);
    try {
      const data = await api.getCalendarEvents(year, month);
      setEvents(Array.isArray(data) ? data : []);
    } catch (err) {
      if (err.status === 401) return onSessionExpired();
      showToast(err.message || "Failed to load calendar events", "error");
    } finally {
      setLoading(false);
    }
  }, [year, month, onSessionExpired, showToast]);

  useEffect(() => {
    loadEvents();
  }, [loadEvents]);

  const eventsByDay = useMemo(() => {
    const map = new Map();
    for (const ev of events) {
      const key = String(ev.date);
      if (!map.has(key)) map.set(key, []);
      map.get(key).push(ev);
    }
    return map;
  }, [events]);

  const firstDayOffset = new Date(year, month - 1, 1).getDay();
  const daysInMonth = new Date(year, month, 0).getDate();
  const monthLabel = new Date(year, month - 1, 1).toLocaleDateString("en-IN", {
    month: "long",
    year: "numeric",
  });

  const goPrev = () => {
    if (month === 1) {
      setYear((y) => y - 1);
      setMonth(12);
    } else {
      setMonth((m) => m - 1);
    }
    setSelectedDate(null);
  };

  const goNext = () => {
    if (month === 12) {
      setYear((y) => y + 1);
      setMonth(1);
    } else {
      setMonth((m) => m + 1);
    }
    setSelectedDate(null);
  };

  const pad = (n) => String(n).padStart(2, "0");
  const todayIso = `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())}`;

  const cells = [];
  for (let i = 0; i < firstDayOffset; i++) cells.push(null);
  for (let d = 1; d <= daysInMonth; d++) cells.push(d);

  const visibleEvents = selectedDate ? eventsByDay.get(selectedDate) || [] : events;

  return (
    <div className="section-fade-in">
      <div className={embedded ? "embedded-toolbar" : "page-header"}>
        {!embedded ? (
          <div>
            <div className="page-eyebrow">
              <CalendarDays size={14} /> Schedule View
            </div>
            <h1 className="page-title">Payment Calendar</h1>
            <p className="page-subtitle">
              Track upcoming debits, scheduled reminders, and free trial expiries across the month.
            </p>
          </div>
        ) : (
          <div className="fs-sm text-secondary">
            Click any date to inspect renewals, reminders, and free trial expiries.
          </div>
        )}
        <div className="header-actions">
          <button type="button" className="btn btn-secondary btn-sm" onClick={goPrev} aria-label="Previous month">
            <ChevronLeft size={16} />
          </button>
          <span className="summary-pill fw-700" style={{ minWidth: "150px", justifyContent: "center" }}>
            {monthLabel}
          </span>
          <button type="button" className="btn btn-secondary btn-sm" onClick={goNext} aria-label="Next month">
            <ChevronRight size={16} />
          </button>
        </div>
      </div>

      <div className="two-col" style={{ gridTemplateColumns: "1.65fr 1fr", alignItems: "start" }}>
        <div className="card">
          {loading ? (
            <div className="card-loading"><div className="spinner" /><div>Loading schedule...</div></div>
          ) : (
            <div key={`${year}-${month}`} className="cal-month-grid cal-fade-in">
              {WEEKDAYS.map((wd) => (
                <div key={wd} className="fs-xs text-secondary fw-700" style={{ textAlign: "center", paddingBottom: "0.35rem" }}>
                  {wd}
                </div>
              ))}
              {cells.map((day, idx) => {
                if (day === null) return <div key={`e-${idx}`} />;
                const iso = `${year}-${pad(month)}-${pad(day)}`;
                const dayEvents = eventsByDay.get(iso) || [];
                const isToday = iso === todayIso;
                const isSelected = iso === selectedDate;
                return (
                  <button
                    key={iso}
                    type="button"
                    className={`cal-day-cell ${isSelected ? "is-selected" : ""} ${isToday ? "is-today" : ""}`}
                    onClick={() => setSelectedDate(isSelected ? null : iso)}
                  >
                    <span className="num fw-700 fs-xs" style={{ color: isToday ? "var(--brand-accent)" : "var(--text-primary)" }}>
                      {day}
                    </span>
                    {dayEvents.length > 0 && (
                      <div style={{ display: "flex", gap: "3px", flexWrap: "wrap" }}>
                        {dayEvents.slice(0, 4).map((ev) => (
                          <span
                            key={ev.id}
                            title={ev.title}
                            style={{
                              width: "7px",
                              height: "7px",
                              borderRadius: "50%",
                              background:
                                ev.eventType === "PAYMENT"
                                  ? "#7651c9"
                                  : ev.eventType === "TRIAL_EXPIRY"
                                  ? "#dc5555"
                                  : "#d99035",
                            }}
                          />
                        ))}
                        {dayEvents.length > 4 && (
                          <span className="fs-xs text-secondary">+{dayEvents.length - 4}</span>
                        )}
                      </div>
                    )}
                  </button>
                );
              })}
            </div>
          )}

          <div style={{ display: "flex", gap: "1rem", marginTop: "1rem", fontSize: "0.78rem", color: "var(--text-secondary)", flexWrap: "wrap" }}>
            <span className="inline-icon-label"><span style={{ width: 8, height: 8, borderRadius: "50%", background: "#7651c9" }} /> Payment</span>
            <span className="inline-icon-label"><span style={{ width: 8, height: 8, borderRadius: "50%", background: "#d99035" }} /> Reminder</span>
            <span className="inline-icon-label"><span style={{ width: 8, height: 8, borderRadius: "50%", background: "#dc5555" }} /> Trial Expiry</span>
          </div>
        </div>

        <div className="card">
          <div className="card-header-row">
            <div>
              <h3 className="card-title">
                {selectedDate ? formatDateDisplay(selectedDate) : `All ${monthLabel} Events`}
              </h3>
              <p className="card-subtitle">{visibleEvents.length} item(s)</p>
            </div>
            {selectedDate && (
              <button type="button" className="btn btn-ghost btn-sm" onClick={() => setSelectedDate(null)}>
                Show Month
              </button>
            )}
          </div>

          {visibleEvents.length === 0 ? (
            <div className="empty-state" style={{ padding: "1.5rem 0.5rem" }}>
              No scheduled payments, reminders, or trial expiries here.
            </div>
          ) : (
            <div key={selectedDate || "month"} className="timeline-list section-fade-in">
              {visibleEvents.map((ev) => (
                <div className="timeline-item" key={ev.id}>
                  <div>
                    <div className="merchant-name">
                      {ev.autopayId ? (
                        <Link to={`/autopays/${ev.autopayId}`} style={{ color: "inherit", textDecoration: "none" }}>
                          {ev.title}
                        </Link>
                      ) : (
                        ev.title
                      )}
                    </div>
                    <div className="merchant-sub">
                      {formatDateDisplay(ev.date)} · {ev.subtitle}
                    </div>
                  </div>
                  <div style={{ textAlign: "right" }}>
                    {ev.amount !== null && ev.amount !== undefined && (
                      <div className="num fw-700 fs-sm">{formatCurrency(ev.amount, ev.currency)}</div>
                    )}
                    <StatusBadge status={ev.eventType === "TRIAL_EXPIRY" ? "WARNING" : ev.status} />
                  </div>
                </div>
              ))}
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
