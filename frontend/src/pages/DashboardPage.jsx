import React, { useEffect, useMemo, useState } from "react";
import { Link } from "react-router-dom";
import {
  ArrowRight,
  BarChart3,
  BellOff,
  BellRing,
  CalendarClock,
  CheckCircle2,
  CreditCard,
  IndianRupee,
<<<<<<< HEAD
=======
  PieChart,
>>>>>>> 32c9b694860aa3acaa5af55e240ea7cdcc8fe806
  PlusCircle,
  ReceiptIndianRupee,
} from "lucide-react";
import { api } from "../api/apiClient";
import EmptyState from "../components/EmptyState";
import MonthlySpendBarChart from "../components/MonthlySpendBarChart";
import PaymentMethodBadge from "../components/PaymentMethodBadge";
import SpendDonutChart from "../components/SpendDonutChart";
import StatusBadge from "../components/StatusBadge";
import {
  formatCycleLabel,
  formatDateDisplay,
  formatDueBadge,
  formatINR,
  toMonthlyEquivalent,
} from "../utils/formatters";

export default function DashboardPage({ user, onSessionExpired, showToast }) {
  const firstName = (user?.fullName || "there").trim().split(/\s+/)[0];
  const [summary, setSummary] = useState(null);
  const [autopays, setAutopays] = useState([]);
  const [transactions, setTransactions] = useState([]);
  const [loading, setLoading] = useState(true);
  const [allocationView, setAllocationView] = useState("METHOD");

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

  const activeAutopays = useMemo(
    () => autopays.filter((a) => a.status === "ACTIVE"),
    [autopays]
  );

  const pausedCount = useMemo(
    () => autopays.filter((a) => a.status === "PAUSED").length,
    [autopays]
  );

  const totalMonthly = Number(summary?.monthlyRecurringTotal || 0);
  const annualizedTotal = totalMonthly * 12;

  const cycleAllocation = useMemo(() => {
    return ["MONTHLY", "WEEKLY", "QUARTERLY", "YEARLY"]
      .map((cycle) => {
        const items = activeAutopays.filter((a) => a.billingCycle === cycle);
        const value = items.reduce(
          (sum, item) => sum + toMonthlyEquivalent(item.amount, item.billingCycle),
          0
        );
        return {
          key: cycle,
          label: formatCycleLabel(cycle),
          count: items.length,
          value,
        };
      })
      .filter((entry) => entry.count > 0);
  }, [activeAutopays]);

  const methodAllocation = useMemo(() => {
    const methodMap = new Map();
    for (const ap of activeAutopays) {
      const key = ap.paymentMethod || "Other";
      const current = methodMap.get(key) || { key, label: key, count: 0, value: 0 };
      current.count += 1;
      current.value += toMonthlyEquivalent(ap.amount, ap.billingCycle);
      methodMap.set(key, current);
    }
    return Array.from(methodMap.values()).sort((a, b) => b.value - a.value);
  }, [activeAutopays]);

  const activeBreakdown = allocationView === "METHOD" ? methodAllocation : cycleAllocation;

  const upcomingSorted = useMemo(() => {
    const list = summary?.upcomingPayments || [];
    return [...list].sort((a, b) =>
      String(a.nextPaymentDate || "").localeCompare(String(b.nextPaymentDate || ""))
    );
  }, [summary]);

  const upcomingAmountTotal = useMemo(
    () => upcomingSorted.reduce((sum, ap) => sum + Number(ap.amount || 0), 0),
    [upcomingSorted]
  );

  const successfulTransactions = useMemo(
    () => transactions.filter((t) => t.transactionStatus === "SUCCESSFUL"),
    [transactions]
  );

  const settledTotal = useMemo(
    () => successfulTransactions.reduce((sum, t) => sum + Number(t.amount || 0), 0),
    [successfulTransactions]
  );

  if (loading) {
    return (
<<<<<<< HEAD
      <div className="card card-loading">
        <div className="spinner" />
=======
      <div className="card loading-card">
        <div className="spinner" style={{ margin: "0 auto 0.75rem" }} />
>>>>>>> 32c9b694860aa3acaa5af55e240ea7cdcc8fe806
        <div>Loading your live financial overview...</div>
      </div>
    );
  }

  const isBrandNewWorkspace =
    (summary?.totalAutopaysCount ?? 0) === 0 && transactions.length === 0;

  return (
    <div>
<<<<<<< HEAD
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
=======
      {isBrandNewWorkspace && (
        <section className="onboarding-card">
          <div>
            <div className="onboarding-kicker">
              <CreditCard size={14} />
              <span>Workspace Ready</span>
>>>>>>> 32c9b694860aa3acaa5af55e240ea7cdcc8fe806
            </div>
            <h2 className="onboarding-title">Add your first recurring autopay mandate</h2>
            <p className="onboarding-copy">
              Your account currently has no mandates or recorded transactions. Once you add an
              autopay, your monthly recurring totals, spend breakdown charts, and upcoming reminder
              alerts will populate automatically from your real records.
            </p>
          </div>
          <Link to="/autopays/new" className="btn btn-primary">
            <PlusCircle size={16} />
            <span>Create First Mandate</span>
          </Link>
        </section>
      )}

<<<<<<< HEAD
        <div className="kpi-card dash-stagger" style={{ "--stagger": 2 }}>
=======
      {/* Top 4 KPI Row */}
      <div className="kpi-grid-4">
        <div className="kpi-card kpi-card-hero">
>>>>>>> 32c9b694860aa3acaa5af55e240ea7cdcc8fe806
          <div className="kpi-top">
            <span className="kpi-label">Monthly Recurring Load</span>
            <span className="kpi-icon">
              <IndianRupee size={18} />
            </span>
          </div>
          <div className="kpi-value num">{formatINR(summary?.monthlyRecurringTotal)}</div>
          <div className="kpi-foot">
            {totalMonthly > 0
              ? `≈ ${formatINR(annualizedTotal)} annualized across active cycles`
              : "No active recurring commitments yet"}
          </div>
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
            Out of {summary?.totalAutopaysCount ?? 0} total
            {pausedCount > 0 ? ` (${pausedCount} paused)` : ""}
          </div>
        </div>

        <div className="kpi-card">
          <div className="kpi-top">
            <span className="kpi-label">Upcoming Active Debits</span>
            <span className="kpi-icon kpi-icon-teal">
              <CalendarClock size={18} />
            </span>
          </div>
          <div className="kpi-value num">{summary?.upcomingPaymentsCount ?? 0}</div>
          <div className="kpi-foot num">
            {upcomingSorted.length > 0
              ? `${formatINR(upcomingAmountTotal)} scheduled • Next ${formatDateDisplay(
                  upcomingSorted[0].nextPaymentDate
                )}`
              : "No active debits scheduled from today"}
          </div>
        </div>

<<<<<<< HEAD
      {/* Middle Bento Row: Pending Reminders + Monthly Burn by Cycle + Funding Channel Exposure */}
      <div className="bento-mid-grid">
        <div className="kpi-card dash-stagger" style={{ "--stagger": 4 }}>
=======
        <div className="kpi-card">
>>>>>>> 32c9b694860aa3acaa5af55e240ea7cdcc8fe806
          <div className="kpi-top">
            <span className="kpi-label">Pending Reminders</span>
            <span className="kpi-icon kpi-icon-peach">
              <BellRing size={18} />
            </span>
          </div>
          <div className="kpi-value num">{summary?.pendingRemindersCount ?? 0}</div>
          <div className="kpi-foot">
            Dispatched daily at 9:00 AM IST • {successfulTransactions.length} settled logged
          </div>
        </div>
      </div>

<<<<<<< HEAD
        <div className="card card-interactive dash-stagger" style={{ "--stagger": 5 }}>
          <div className="card-header-row" style={{ marginBottom: "0.75rem" }}>
=======
      {/* Middle Analytics Row (Real Data Charts Only) */}
      <div className="two-col">
        <div className="card">
          <div className="card-header-row">
>>>>>>> 32c9b694860aa3acaa5af55e240ea7cdcc8fe806
            <div>
              <h3 className="card-title">Recurring Spend Allocation</h3>
              <p className="card-subtitle">
                Normalized monthly commitment across active mandates
              </p>
            </div>

            {activeAutopays.length > 0 && (
              <div className="segmented-toggle" role="tablist" aria-label="Allocation grouping">
                <button
                  type="button"
                  role="tab"
                  aria-selected={allocationView === "METHOD"}
                  className={`segmented-btn ${
                    allocationView === "METHOD" ? "segmented-btn-active" : ""
                  }`}
                  onClick={() => setAllocationView("METHOD")}
                >
                  Channel
                </button>
                <button
                  type="button"
                  role="tab"
                  aria-selected={allocationView === "CYCLE"}
                  className={`segmented-btn ${
                    allocationView === "CYCLE" ? "segmented-btn-active" : ""
                  }`}
                  onClick={() => setAllocationView("CYCLE")}
                >
                  Cycle
                </button>
              </div>
            )}
          </div>

          {activeBreakdown.length === 0 ? (
            <EmptyState
              compact
              icon={PieChart}
              title="No active mandates to chart"
              description="Add an active autopay mandate to see how your monthly recurring spend breaks down."
              action={
                <Link to="/autopays/new" className="btn btn-secondary btn-sm">
                  <PlusCircle size={14} />
                  <span>Add Mandate</span>
                </Link>
              }
            />
          ) : (
            <SpendDonutChart
              items={activeBreakdown}
              totalValue={totalMonthly}
              unitLabel="Monthly Load"
            />
          )}
        </div>

<<<<<<< HEAD
        <div className="card card-interactive dash-stagger" style={{ "--stagger": 6 }}>
          <div className="card-header-row" style={{ marginBottom: "0.75rem" }}>
=======
        <div className="card">
          <div className="card-header-row">
>>>>>>> 32c9b694860aa3acaa5af55e240ea7cdcc8fe806
            <div>
              <h3 className="card-title">Recorded Payment Volume</h3>
              <p className="card-subtitle">
                {transactions.length > 0
                  ? `${formatINR(settledTotal)} settled across ${successfulTransactions.length} payment(s)`
                  : "Monthly settled volume from your transaction ledger"}
              </p>
            </div>
            <Link to="/transactions" className="btn btn-ghost btn-sm">
              <span>Ledger</span>
              <ArrowRight size={14} />
            </Link>
          </div>

          {transactions.length === 0 ? (
            <EmptyState
              compact
              icon={BarChart3}
              title="No payment history recorded"
              description="Recorded payments will appear here grouped by month so you can track actual spend over time."
              action={
                autopays.length > 0 ? (
                  <Link to="/transactions" className="btn btn-secondary btn-sm">
                    <ReceiptIndianRupee size={14} />
                    <span>Record Payment</span>
                  </Link>
                ) : null
              }
            />
          ) : (
            <MonthlySpendBarChart transactions={transactions} />
          )}
        </div>
      </div>

<<<<<<< HEAD
      {/* Bottom Bento Row: Upcoming Active Payments + Scheduled Alert Queue */}
      <div className="two-col dash-stagger" style={{ "--stagger": 7 }}>
        <div className="card">
          <div className="card-header-row">
=======
      {/* Bottom Row: Upcoming Active Payments + Scheduled Alert Queue */}
      <div className="two-col">
        <div className="card" style={{ padding: 0, overflow: "hidden" }}>
          <div className="card-header-row" style={{ padding: "1.25rem 1.35rem 0.75rem", marginBottom: 0 }}>
>>>>>>> 32c9b694860aa3acaa5af55e240ea7cdcc8fe806
            <div>
              <h3 className="card-title">Upcoming Active Payments</h3>
              <p className="card-subtitle">Active autopays with next debit on or after today</p>
            </div>
            <Link to="/autopays" className="btn btn-ghost btn-sm">
              <span>Manage All</span>
              <ArrowRight size={14} />
            </Link>
          </div>

          {upcomingSorted.length === 0 ? (
            <EmptyState
              compact
              icon={CalendarClock}
              title="No upcoming active payments"
              description="Active mandates scheduled from today onward will appear in this queue."
            />
          ) : (
            <div className="table-wrap">
              <table className="data-table responsive-table">
                <thead>
                  <tr>
                    <th>Merchant</th>
                    <th>Amount</th>
                    <th>Next Date</th>
                    <th>Channel</th>
                  </tr>
                </thead>
                <tbody>
                  {upcomingSorted.map((ap) => {
                    const dueInfo = formatDueBadge(ap.nextPaymentDate);
                    return (
                      <tr key={ap.id}>
                        <td className="td-primary">
                          <div className="merchant-cell">
                            <div className="merchant-avatar">
                              {(ap.merchantName || "A")[0].toUpperCase()}
                            </div>
                            <div>
                              <div className="merchant-name">{ap.merchantName}</div>
                              <div className="merchant-sub">{formatCycleLabel(ap.billingCycle)}</div>
                            </div>
                          </div>
                        </td>
                        <td data-label="Amount" className="num" style={{ fontWeight: 700 }}>
                          {formatINR(ap.amount)}
                        </td>
                        <td data-label="Next Date">
                          <div>{formatDateDisplay(ap.nextPaymentDate)}</div>
                          {dueInfo && (
                            <span
                              className={`badge badge-${dueInfo.tone}`}
                              style={{ marginTop: "0.2rem" }}
                            >
                              {dueInfo.label}
                            </span>
                          )}
                        </td>
                        <td data-label="Channel">
                          <PaymentMethodBadge method={ap.paymentMethod} />
                        </td>
                      </tr>
                    );
                  })}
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
            <EmptyState
              compact
              icon={BellOff}
              title="No scheduled reminders"
              description="Reminders are created automatically when you set up active mandates."
            />
          ) : (
            <div className="timeline-list">
              {summary.recentReminders.map((rem) => (
                <div className="timeline-item" key={rem.id}>
                  <div>
<<<<<<< HEAD
                    <div className="merchant-name">{rem.merchantName}</div>
                    <div className="merchant-sub">
=======
                    <div style={{ fontWeight: 600, fontSize: "0.9rem", color: "var(--text-primary)" }}>
                      {rem.merchantName}
                    </div>
                    <div style={{ fontSize: "0.78rem", color: "var(--text-muted)", marginTop: "0.15rem" }}>
>>>>>>> 32c9b694860aa3acaa5af55e240ea7cdcc8fe806
                      {formatDateDisplay(rem.reminderDate)} •{" "}
                      {rem.daysBefore === 0 ? "Payment Day" : `${rem.daysBefore} day(s) before`} •{" "}
                      <span className="num" style={{ fontWeight: 600, color: "var(--text-secondary)" }}>
                        {formatINR(rem.amount)}
                      </span>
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
