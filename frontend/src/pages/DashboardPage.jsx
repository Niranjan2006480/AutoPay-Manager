import React, { useEffect, useState } from "react";
import { Link } from "react-router-dom";
import {
  AlertTriangle,
  ArrowRight,
  BellRing,
  CalendarClock,
  CheckCircle2,
  IndianRupee,
  PauseCircle,
  PlusCircle,
  ReceiptIndianRupee,
  RefreshCw,
  Sparkles,
  Timer,
  TrendingUp,
} from "lucide-react";
import { api } from "../api/apiClient";
import {
  CategoryBarChart,
  MonthlyVsYearlyChart,
  SpendingTrendChart,
  StatusDonutChart,
} from "../components/Charts";
import PaymentMethodBadge from "../components/PaymentMethodBadge";
import RecurringCycleHero from "../components/RecurringCycleHero";
import StatusBadge from "../components/StatusBadge";
import { formatCurrency, formatCycleLabel, formatDateDisplay, formatINR } from "../utils/formatters";

export default function DashboardPage({ user, onSessionExpired, showToast }) {
  const firstName = (user?.fullName || "there").trim().split(/\s+/)[0];
  const [analytics, setAnalytics] = useState(null);
  const [insights, setInsights] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  const loadDashboard = async () => {
    setLoading(true);
    setError("");
    try {
      const [data, ins] = await Promise.all([
        api.getDashboardAnalytics(),
        api.getInsights ? Promise.resolve(api.getInsights()).catch(() => []) : Promise.resolve([]),
      ]);
      setAnalytics(data);
      setInsights(Array.isArray(ins) ? ins : []);
    } catch (err) {
      if (err.status === 401) {
        onSessionExpired();
        return;
      }
      setError(err.message || "Failed to load dashboard overview.");
      showToast(err.message || "Failed to load dashboard overview", "error");
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadDashboard();
  }, []);

  if (loading) {
    return (
      <div className="card card-loading">
        <div className="spinner" />
        <div>Loading your live financial overview...</div>
      </div>
    );
  }

  if (error && !analytics) {
    return (
      <div className="card">
        <div className="alert-banner alert-error">
          <AlertTriangle size={18} />
          <span>{error}</span>
        </div>
        <button type="button" className="btn btn-primary" onClick={loadDashboard}>
          <RefreshCw size={15} />
          <span>Retry</span>
        </button>
      </div>
    );
  }

  const data = analytics || {};

  return (
    <div>
      <section className="dash-hero-layout dash-stagger" style={{ "--stagger": 0 }}>
        <div className="dash-hero-left">
          <div className="page-eyebrow">
            <span className="hero-live-dot" aria-hidden="true" />
            <span>Financial Overview</span>
          </div>
          <h1 className="page-title">Welcome back, {firstName}</h1>
          <p className="page-subtitle">
            Live metrics, recurring expenditure projections, overdue alerts, and recent activity.
          </p>
          <div className="header-actions dash-hero-actions">
            <Link to="/insights" className="btn btn-secondary btn-pill">
              <Sparkles size={15} />
              <span>Insights</span>
            </Link>
            <Link to="/transactions" className="btn btn-secondary btn-pill">
              <ReceiptIndianRupee size={15} />
              <span>Record Payment</span>
            </Link>
            <Link to="/autopays/new" className="btn btn-primary btn-pill">
              <PlusCircle size={15} />
              <span>New Mandate</span>
            </Link>
          </div>
        </div>

        <div className="dash-hero-right">
          <RecurringCycleHero analytics={data} />
        </div>
      </section>

      {/* Overdue Warning Banner */}
      {data.overdueSubscriptionsCount > 0 && (
        <div className="alert-banner alert-error" style={{ marginBottom: "1.1rem" }}>
          <AlertTriangle size={18} style={{ flexShrink: 0 }} />
          <div style={{ flex: 1 }}>
            <strong>{data.overdueSubscriptionsCount} overdue payment(s)</strong> need attention.
            Review them and record completed payments or update their next billing date.
          </div>
          <Link to="/autopays" className="btn btn-sm btn-danger-soft">
            Review
          </Link>
        </div>
      )}

      {/* Primary KPI Row */}
      <div className="bento-top-grid">
        <div className="kpi-card kpi-card-hero dash-stagger" style={{ "--stagger": 1 }}>
          <div className="kpi-hero-rupee kpi-hero-float">
            <IndianRupee size={30} strokeWidth={2.4} />
          </div>
          <div className="kpi-hero-body">
            <div className="kpi-label">Monthly Recurring Expenditure</div>
            <div className="kpi-value num">{formatINR(data.monthlyRecurringTotal)}</div>
            <div className="kpi-foot num">
              Yearly projected: <strong>{formatINR(data.yearlyProjectedTotal)}</strong>
            </div>
          </div>
        </div>

        <div className="kpi-card dash-stagger" style={{ "--stagger": 2 }}>
          <div className="kpi-top">
            <span className="kpi-label">Subscriptions Status</span>
            <span className="kpi-icon kpi-icon-mint">
              <CheckCircle2 size={18} />
            </span>
          </div>
          <div className="kpi-value num">{data.activeSubscriptions ?? 0} Active</div>
          <div className="kpi-foot">
            {data.totalSubscriptions ?? 0} total · {data.pausedSubscriptions ?? 0} paused ·{" "}
            {data.cancelledSubscriptions ?? 0} cancelled
          </div>
        </div>

        <div className="kpi-card dash-stagger" style={{ "--stagger": 3 }}>
          <div className="kpi-top">
            <span className="kpi-label">Alerts &amp; Trials</span>
            <span className="kpi-icon kpi-icon-peach">
              <BellRing size={18} />
            </span>
          </div>
          <div className="kpi-value num">{data.pendingRemindersCount ?? 0} Reminders</div>
          <div className="kpi-foot">
            {data.unreadNotificationsCount ?? 0} unread inbox · {data.activeTrialsCount ?? 0} active trials
            {data.expiringTrialsCount > 0 ? ` (${data.expiringTrialsCount} ending soon)` : ""}
          </div>
        </div>
      </div>

      {/* Quick Secondary KPI Strip */}
      <div
        style={{
          display: "grid",
          gridTemplateColumns: "repeat(auto-fit, minmax(180px, 1fr))",
          gap: "0.9rem",
          marginBottom: "1.25rem",
        }}
      >
        <div className="card" style={{ padding: "1rem 1.15rem" }}>
          <div className="fs-xs text-secondary inline-icon-label">
            <TrendingUp size={13} /> Yearly Projected
          </div>
          <div className="fw-700 num fs-lg" style={{ marginTop: "0.3rem" }}>
            {formatINR(data.yearlyProjectedTotal)}
          </div>
        </div>
        <div className="card" style={{ padding: "1rem 1.15rem" }}>
          <div className="fs-xs text-secondary inline-icon-label">
            <CalendarClock size={13} /> Upcoming Debits
          </div>
          <div className="fw-700 num fs-lg" style={{ marginTop: "0.3rem" }}>
            {(data.upcomingPayments || []).length}
          </div>
        </div>
        <div className="card" style={{ padding: "1rem 1.15rem" }}>
          <div className="fs-xs text-secondary inline-icon-label">
            <PauseCircle size={13} /> Paused / Cancelled
          </div>
          <div className="fw-700 num fs-lg" style={{ marginTop: "0.3rem" }}>
            {data.pausedSubscriptions ?? 0} / {data.cancelledSubscriptions ?? 0}
          </div>
        </div>
        <div className="card" style={{ padding: "1rem 1.15rem" }}>
          <div className="fs-xs text-secondary inline-icon-label">
            <Timer size={13} /> Expiring Trials (7d)
          </div>
          <div className="fw-700 num fs-lg" style={{ marginTop: "0.3rem" }}>
            {data.expiringTrialsCount ?? 0}
          </div>
        </div>
      </div>

      {/* Charts Row 1 */}
      <div className="two-col" style={{ marginBottom: "1.25rem" }}>
        <div className="card card-interactive">
          <div className="card-header-row">
            <div>
              <h3 className="card-title">Monthly Spending Trend</h3>
              <p className="card-subtitle">Actual settled transactions over the last 6 months</p>
            </div>
            <Link to="/analytics" className="btn btn-ghost btn-sm">
              <span>Full Analytics</span>
              <ArrowRight size={14} />
            </Link>
          </div>
          <SpendingTrendChart data={data.monthlySpendingTrend} />
        </div>

        <div className="card card-interactive">
          <div className="card-header-row">
            <div>
              <h3 className="card-title">Category-Wise Expenditure</h3>
              <p className="card-subtitle">Active monthly recurring share by category</p>
            </div>
          </div>
          <CategoryBarChart data={data.categoryBreakdown} />
        </div>
      </div>

      {/* Charts Row 2 */}
      <div className="two-col" style={{ marginBottom: "1.25rem" }}>
        <div className="card card-interactive">
          <div className="card-header-row">
            <div>
              <h3 className="card-title">Subscription Status Distribution</h3>
              <p className="card-subtitle">Breakdown across Active, Paused, and Cancelled</p>
            </div>
          </div>
          <StatusDonutChart data={data.statusDistribution} />
        </div>

        <div className="card card-interactive">
          <div className="card-header-row">
            <div>
              <h3 className="card-title">Monthly vs Yearly Spending</h3>
              <p className="card-subtitle">Projected recurring impact per billing frequency</p>
            </div>
          </div>
          <MonthlyVsYearlyChart data={data.monthlyVsYearly} />
        </div>
      </div>

      {/* Upcoming Payments & Recent Activity */}
      <div className="two-col" style={{ marginBottom: "1.25rem" }}>
        <div className="card">
          <div className="card-header-row">
            <div>
              <h3 className="card-title">Upcoming Payments</h3>
              <p className="card-subtitle">Next due active subscriptions</p>
            </div>
            <Link to="/autopays" className="btn btn-ghost btn-sm">
              <span>Manage All</span>
              <ArrowRight size={14} />
            </Link>
          </div>

          {!data.upcomingPayments || data.upcomingPayments.length === 0 ? (
            <div className="empty-state" style={{ padding: "1.75rem 1rem" }}>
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
                  {data.upcomingPayments.slice(0, 6).map((ap) => (
                    <tr key={ap.id}>
                      <td>
                        <Link to={`/autopays/${ap.id}`} className="merchant-name" style={{ textDecoration: "none", color: "inherit" }}>
                          {ap.merchantName}
                        </Link>
                        <div className="merchant-sub">
                          {ap.category || "Other"} · {formatCycleLabel(ap.billingCycle, ap.customIntervalDays)}
                        </div>
                      </td>
                      <td className="num fw-700">{formatCurrency(ap.amount, ap.currency)}</td>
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
              <h3 className="card-title">Upcoming Reminders</h3>
              <p className="card-subtitle">Scheduled pre-debit notifications</p>
            </div>
            <Link to="/reminders" className="btn btn-ghost btn-sm">
              <span>View All</span>
              <ArrowRight size={14} />
            </Link>
          </div>

          {!data.upcomingReminders || data.upcomingReminders.length === 0 ? (
            <div className="empty-state" style={{ padding: "1.75rem 1rem" }}>
              No upcoming reminders right now.
            </div>
          ) : (
            <div className="timeline-list">
              {data.upcomingReminders.map((rem) => (
                <div className="timeline-item" key={rem.id}>
                  <div>
                    <div className="merchant-name">{rem.merchantName}</div>
                    <div className="merchant-sub">
                      {formatDateDisplay(rem.reminderDate)} •{" "}
                      {rem.daysBefore === 0 ? "Payment Day" : `${rem.daysBefore} day(s) before`} •{" "}
                      <span className="num">{formatCurrency(rem.amount, rem.currency)}</span>
                    </div>
                  </div>
                  <StatusBadge status={rem.overdue ? "OVERDUE" : rem.reminderStatus} />
                </div>
              ))}
            </div>
          )}
        </div>
      </div>

      {/* Smart Insights Preview (strictly derived from real DB records) */}
      {insights.length > 0 && (
        <div className="card dash-stagger" style={{ "--stagger": 5, marginBottom: "1.25rem" }}>
          <div className="card-header-row">
            <div>
              <h3 className="card-title inline-icon-label">
                <Sparkles size={16} className="text-accent" />
                <span>Smart Insights ({insights.length})</span>
              </h3>
              <p className="card-subtitle">Rule-based observations calculated from your live records</p>
            </div>
            <Link to="/insights" className="btn btn-ghost btn-sm">
              <span>View All</span>
              <ArrowRight size={14} />
            </Link>
          </div>
          <div className="timeline-list">
            {insights.slice(0, 3).map((ins) => (
              <div className="timeline-item" key={ins.id}>
                <div>
                  <div className="merchant-name">{ins.title}</div>
                  <div className="merchant-sub">{ins.message}</div>
                </div>
                <StatusBadge status={ins.severity} />
              </div>
            ))}
          </div>
        </div>
      )}

      {/* Recent Transactions */}
      <div className="card">
        <div className="card-header-row">
          <div>
            <h3 className="card-title">Recent Transactions</h3>
            <p className="card-subtitle">Latest manually logged and recorded payments</p>
          </div>
          <Link to="/transactions" className="btn btn-ghost btn-sm">
            <span>View Ledger</span>
            <ArrowRight size={14} />
          </Link>
        </div>
        {!data.recentTransactions || data.recentTransactions.length === 0 ? (
          <div className="empty-state" style={{ padding: "1.5rem 1rem" }}>
            No transactions recorded yet.
          </div>
        ) : (
          <div className="table-wrap">
            <table className="data-table">
              <thead>
                <tr>
                  <th>Reference</th>
                  <th>Merchant</th>
                  <th>Amount</th>
                  <th>Date</th>
                  <th>Status</th>
                </tr>
              </thead>
              <tbody>
                {data.recentTransactions.map((tx) => (
                  <tr key={tx.id}>
                    <td className="mono fs-sm">{tx.transactionReference}</td>
                    <td>{tx.merchantName}</td>
                    <td className="num fw-700">{formatCurrency(tx.amount, tx.currency)}</td>
                    <td>{formatDateDisplay(tx.transactionDate)}</td>
                    <td>
                      <StatusBadge status={tx.transactionStatus} />
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </div>
  );
}
