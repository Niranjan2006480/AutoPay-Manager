import React, { useEffect, useState } from "react";
import { Link } from "react-router-dom";
import {
  ArrowRight,
  BellRing,
  CalendarClock,
  CheckCircle2,
  IndianRupee,
  PlusCircle,
  ReceiptIndianRupee,
} from "lucide-react";
import { api } from "../api/apiClient";
import PaymentMethodBadge from "../components/PaymentMethodBadge";
import StatusBadge from "../components/StatusBadge";
import {
  formatCycleLabel,
  formatDateDisplay,
  formatINR,
  toMonthlyEquivalent,
} from "../utils/formatters";

export default function DashboardPage({ user, onSessionExpired, showToast }) {
  const firstName = (user?.fullName || "there").trim().split(/\s+/)[0];
  const [summary, setSummary] = useState(null);
  const [autopays, setAutopays] = useState([]);
  const [transactions, setTransactions] = useState([]);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    let active = true;
    async function loadDashboard() {
      setLoading(true);
      try {
        const [summaryData, autopaysData, txData] = await Promise.all([
          api.getDashboardSummary(),
          api.getAutopays(),
          api.getAllTransactions(),
        ]);
        if (!active) return;
        setSummary(summaryData);
        setAutopays(autopaysData || []);
        setTransactions(txData || []);
      } catch (err) {
        if (err.status === 401) {
          onSessionExpired();
          return;
        }
        showToast(err.message || "Failed to load dashboard overview", "error");
      } finally {
        if (active) setLoading(false);
      }
    }
    loadDashboard();
    return () => {
      active = false;
    };
  }, [onSessionExpired, showToast]);

  const activeAutopays = autopays.filter((a) => a.status === "ACTIVE");
  const totalMonthly = Number(summary?.monthlyRecurringTotal || 0);

  const cycleBreakdown = ["MONTHLY", "WEEKLY", "QUARTERLY", "YEARLY"]
    .map((cycle) => {
      const items = activeAutopays.filter((a) => a.billingCycle === cycle);
      const monthlyValue = items.reduce(
        (sum, item) => sum + toMonthlyEquivalent(item.amount, item.billingCycle),
        0
      );
      return { cycle, count: items.length, monthlyValue };
    })
    .filter((entry) => entry.count > 0);

  const methodMap = new Map();
  for (const ap of activeAutopays) {
    const key = ap.paymentMethod || "Other";
    const current = methodMap.get(key) || { method: key, count: 0, monthlyValue: 0 };
    current.count += 1;
    current.monthlyValue += toMonthlyEquivalent(ap.amount, ap.billingCycle);
    methodMap.set(key, current);
  }
  const methodBreakdown = Array.from(methodMap.values()).sort(
    (a, b) => b.monthlyValue - a.monthlyValue
  );

  const successfulTransactions = transactions.filter(
    (t) => t.transactionStatus === "SUCCESSFUL"
  );

  if (loading) {
    return (
      <div className="card card-loading">
        <div className="spinner" />
        <div>Loading your live financial overview...</div>
      </div>
    );
  }

  return (
    <div>
      {/* Editorial Welcome Header */}
      <div className="page-header dash-stagger" style={{ "--stagger": 0 }}>
        <div>
          <div className="page-eyebrow">
            <span className="hero-live-dot" aria-hidden="true" />
            <span>Financial Overview</span>
          </div>
          <h1 className="page-title">Welcome back, {firstName}</h1>
          <p className="page-subtitle">
            Monitor active recurring commitments, upcoming debits, and scheduled pre-debit alerts at a glance.
          </p>
        </div>
        <div className="header-actions">
          <Link to="/transactions" className="btn btn-secondary btn-pill">
            <ReceiptIndianRupee size={16} />
            <span>Record Payment</span>
          </Link>
          <Link to="/autopays/new" className="btn btn-primary btn-pill">
            <PlusCircle size={16} />
            <span>New Mandate</span>
          </Link>
        </div>
      </div>

      {/* Top Bento Row: Hero Monthly Recurring Load + Upcoming Active Debits + Active Mandates */}
      <div className="bento-top-grid">
        <div className="kpi-card kpi-card-hero dash-stagger" style={{ "--stagger": 1 }}>
          <div className="kpi-hero-rupee kpi-hero-float">
            <IndianRupee size={30} strokeWidth={2.4} />
          </div>
          <div className="kpi-hero-body">
            <div className="kpi-label">Monthly Recurring Load</div>
            <div className="kpi-value num">{formatINR(summary?.monthlyRecurringTotal)}</div>
            <div className="kpi-foot">
              Normalized across active cycles, {successfulTransactions.length} paid logged.
            </div>
          </div>
        </div>

        <div className="kpi-card dash-stagger" style={{ "--stagger": 2 }}>
          <div className="kpi-top">
            <span className="kpi-label">Upcoming Active Debits</span>
            <span className="kpi-icon kpi-icon-teal">
              <CalendarClock size={18} />
            </span>
          </div>
          <div className="kpi-value num">{summary?.upcomingPaymentsCount ?? 0}</div>
          <div className="kpi-foot">Active subscriptions scheduled from today onward.</div>
        </div>

        <div className="kpi-card dash-stagger" style={{ "--stagger": 3 }}>
          <div className="kpi-top">
            <span className="kpi-label">Active Mandates</span>
            <span className="kpi-icon kpi-icon-mint">
              <CheckCircle2 size={18} />
            </span>
          </div>
          <div className="kpi-value num">{summary?.activeAutopaysCount ?? 0}</div>
          <div className="kpi-foot">
            Out of {summary?.totalAutopaysCount ?? 0} total saved mandates.
          </div>
        </div>
      </div>

      {/* Middle Bento Row: Pending Reminders + Monthly Burn by Cycle + Funding Channel Exposure */}
      <div className="bento-mid-grid">
        <div className="kpi-card dash-stagger" style={{ "--stagger": 4 }}>
          <div className="kpi-top">
            <span className="kpi-label">Pending Reminders</span>
            <span className="kpi-icon kpi-icon-peach">
              <BellRing size={18} />
            </span>
          </div>
          <div className="kpi-value num">{summary?.pendingRemindersCount ?? 0}</div>
          <div className="kpi-foot">Dispatched daily at 9:00 AM IST.</div>
        </div>

        <div className="card card-interactive dash-stagger" style={{ "--stagger": 5 }}>
          <div className="card-header-row" style={{ marginBottom: "0.75rem" }}>
            <div>
              <h3 className="card-title">Monthly Burn by Billing Cycle</h3>
              <p className="card-subtitle">Normalized ₹/month distribution</p>
            </div>
          </div>

          {cycleBreakdown.length === 0 ? (
            <div className="empty-state" style={{ padding: "1rem 0.5rem", fontSize: "0.85rem" }}>
              No active mandates yet. Add a mandate to visualize cycle allocation.
            </div>
          ) : (
            cycleBreakdown.map((item) => {
              const pct =
                totalMonthly > 0
                  ? Math.min(100, Math.round((item.monthlyValue / totalMonthly) * 100))
                  : 0;
              return (
                <div className="bar-row" key={item.cycle}>
                  <div className="bar-label-line">
                    <span>
                      {formatCycleLabel(item.cycle)} ({item.count})
                    </span>
                    <span className="num">
                      {formatINR(item.monthlyValue)}/mo • {pct}%
                    </span>
                  </div>
                  <div className="bar-track">
                    <div className="bar-fill" style={{ width: `${pct}%` }} />
                  </div>
                </div>
              );
            })
          )}
        </div>

        <div className="card card-interactive dash-stagger" style={{ "--stagger": 6 }}>
          <div className="card-header-row" style={{ marginBottom: "0.75rem" }}>
            <div>
              <h3 className="card-title">Funding Channel Exposure</h3>
              <p className="card-subtitle">Monthly commitment by payment method</p>
            </div>
          </div>

          {methodBreakdown.length === 0 ? (
            <div className="empty-state" style={{ padding: "1rem 0.5rem", fontSize: "0.85rem" }}>
              No active payment channels found yet.
            </div>
          ) : (
            methodBreakdown.map((item) => {
              const pct =
                totalMonthly > 0
                  ? Math.min(100, Math.round((item.monthlyValue / totalMonthly) * 100))
                  : 0;
              return (
                <div className="bar-row" key={item.method}>
                  <div className="bar-label-line">
                    <span>
                      {item.method} ({item.count})
                    </span>
                    <span className="num">
                      {formatINR(item.monthlyValue)}/mo • {pct}%
                    </span>
                  </div>
                  <div className="bar-track">
                    <div className="bar-fill bar-fill-mint" style={{ width: `${pct}%` }} />
                  </div>
                </div>
              );
            })
          )}
        </div>
      </div>

      {/* Bottom Bento Row: Upcoming Active Payments + Scheduled Alert Queue */}
      <div className="two-col dash-stagger" style={{ "--stagger": 7 }}>
        <div className="card">
          <div className="card-header-row">
            <div>
              <h3 className="card-title">Upcoming Active Payments</h3>
              <p className="card-subtitle">Active autopays with next debit on or after today</p>
            </div>
            <Link to="/autopays" className="btn btn-ghost btn-sm">
              <span>Manage All</span>
              <ArrowRight size={14} />
            </Link>
          </div>

          {!summary?.upcomingPayments || summary.upcomingPayments.length === 0 ? (
            <div className="empty-state" style={{ padding: "2rem 1rem" }}>
              No upcoming active payments found.
            </div>
          ) : (
            <div className="table-wrap">
              <table className="data-table">
                <thead>
                  <tr>
                    <th>Merchant</th>
                    <th>Amount</th>
                    <th>Next Date</th>
                    <th>Channel</th>
                  </tr>
                </thead>
                <tbody>
                  {summary.upcomingPayments.map((ap) => (
                    <tr key={ap.id}>
                      <td>
                        <div className="merchant-name">{ap.merchantName}</div>
                        <div className="merchant-sub">{formatCycleLabel(ap.billingCycle)}</div>
                      </td>
                      <td className="num" style={{ fontWeight: 700 }}>
                        {formatINR(ap.amount)}
                      </td>
                      <td>{formatDateDisplay(ap.nextPaymentDate)}</td>
                      <td>
                        <PaymentMethodBadge method={ap.paymentMethod} />
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>

        <div className="card">
          <div className="card-header-row">
            <div>
              <h3 className="card-title">Scheduled Alert Queue</h3>
              <p className="card-subtitle">Earliest reminders across your recurring mandates</p>
            </div>
            <Link to="/reminders" className="btn btn-ghost btn-sm">
              <span>View All</span>
              <ArrowRight size={14} />
            </Link>
          </div>

          {!summary?.recentReminders || summary.recentReminders.length === 0 ? (
            <div className="empty-state" style={{ padding: "2rem 1rem" }}>
              No scheduled reminders yet.
            </div>
          ) : (
            <div className="timeline-list">
              {summary.recentReminders.map((rem) => (
                <div className="timeline-item" key={rem.id}>
                  <div>
                    <div className="merchant-name">{rem.merchantName}</div>
                    <div className="merchant-sub">
                      {formatDateDisplay(rem.reminderDate)} •{" "}
                      {rem.daysBefore === 0 ? "Payment Day" : `${rem.daysBefore} day(s) before`} •{" "}
                      <span className="num">{formatINR(rem.amount)}</span>
                    </div>
                  </div>
                  <StatusBadge status={rem.reminderStatus} />
                </div>
              ))}
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
