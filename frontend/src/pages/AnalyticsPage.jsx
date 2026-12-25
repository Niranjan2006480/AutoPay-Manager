import React, { useEffect, useState } from "react";
import { AlertTriangle, BarChart3, RefreshCw, TrendingUp } from "lucide-react";
import { api } from "../api/apiClient";
import {
  CategoryBarChart,
  MonthlyVsYearlyChart,
  SpendingTrendChart,
  StatusDonutChart,
} from "../components/Charts";
import { formatCycleLabel, formatINR } from "../utils/formatters";

export default function AnalyticsPage({ onSessionExpired, showToast }) {
  const [analytics, setAnalytics] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  const load = async () => {
    setLoading(true);
    setError("");
    try {
      const data = await api.getDashboardAnalytics();
      setAnalytics(data);
    } catch (err) {
      if (err.status === 401) return onSessionExpired();
      setError(err.message || "Failed to load analytics");
      showToast(err.message || "Failed to load analytics", "error");
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
  }, []);

  if (loading) {
    return (
      <div className="card card-loading">
        <div className="spinner" />
        <div>Computing spending analytics from your database records...</div>
      </div>
    );
  }

  if (error) {
    return (
      <div className="card">
        <div className="alert-banner alert-error">
          <AlertTriangle size={18} />
          <span>{error}</span>
        </div>
        <button type="button" className="btn btn-primary" onClick={load}>
          <RefreshCw size={15} /> Retry
        </button>
      </div>
    );
  }

  const data = analytics || {};
  const categories = data.categoryBreakdown || [];
  const cycles = data.monthlyVsYearly || [];

  return (
    <div>
      <div className="page-header">
        <div>
          <div className="page-eyebrow">
            <BarChart3 size={14} /> Spending Intelligence
          </div>
          <h1 className="page-title">Spending Analytics</h1>
          <p className="page-subtitle">
            Real-time expenditure breakdowns, billing cycle forecasts, and historical transaction trends.
          </p>
        </div>
        <div className="header-actions">
          <div className="summary-pill">
            <TrendingUp size={14} />
            <span>Projected yearly:</span>
            <strong className="num">{formatINR(data.yearlyProjectedTotal)}</strong>
          </div>
        </div>
      </div>

      <div className="two-col" style={{ marginBottom: "1.25rem" }}>
        <div className="card">
          <div className="card-header-row">
            <div>
              <h3 className="card-title">Monthly Spending Trend</h3>
              <p className="card-subtitle">Settled transaction totals (last 6 months)</p>
            </div>
          </div>
          <SpendingTrendChart data={data.monthlySpendingTrend} />
        </div>

        <div className="card">
          <div className="card-header-row">
            <div>
              <h3 className="card-title">Subscription Status Distribution</h3>
              <p className="card-subtitle">Lifecycle overview across all saved plans</p>
            </div>
          </div>
          <StatusDonutChart data={data.statusDistribution} />
        </div>
      </div>

      <div className="two-col" style={{ marginBottom: "1.25rem" }}>
        <div className="card">
          <div className="card-header-row">
            <div>
              <h3 className="card-title">Category-Wise Expenditure</h3>
              <p className="card-subtitle">Normalized monthly spend per category</p>
            </div>
          </div>
          <CategoryBarChart data={categories} />
        </div>

        <div className="card">
          <div className="card-header-row">
            <div>
              <h3 className="card-title">Monthly vs Yearly Spending</h3>
              <p className="card-subtitle">Comparison by billing frequency</p>
            </div>
          </div>
          <MonthlyVsYearlyChart data={cycles} />
        </div>
      </div>

      <div className="two-col">
        <div className="card card-flush">
          <div style={{ padding: "1.25rem 1.25rem 0.5rem" }}>
            <h3 className="card-title">Category Breakdown Table</h3>
          </div>
          {categories.length === 0 ? (
            <div className="empty-state" style={{ padding: "1.5rem" }}>No active categories yet.</div>
          ) : (
            <div className="table-wrap">
              <table className="data-table">
                <thead>
                  <tr>
                    <th>Category</th>
                    <th>Active</th>
                    <th>Monthly Eq.</th>
                    <th>Yearly Projected</th>
                  </tr>
                </thead>
                <tbody>
                  {categories.map((c) => (
                    <tr key={c.category}>
                      <td className="fw-600">{c.category}</td>
                      <td className="num">{c.count}</td>
                      <td className="num">{formatINR(c.monthlyAmount)}</td>
                      <td className="num fw-700">{formatINR(c.yearlyAmount)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>

        <div className="card card-flush">
          <div style={{ padding: "1.25rem 1.25rem 0.5rem" }}>
            <h3 className="card-title">Billing Frequency Forecast</h3>
          </div>
          {cycles.length === 0 ? (
            <div className="empty-state" style={{ padding: "1.5rem" }}>No active cycles yet.</div>
          ) : (
            <div className="table-wrap">
              <table className="data-table">
                <thead>
                  <tr>
                    <th>Cycle</th>
                    <th>Plans</th>
                    <th>Monthly Eq.</th>
                    <th>Yearly Projected</th>
                  </tr>
                </thead>
                <tbody>
                  {cycles.map((c) => (
                    <tr key={c.cycle}>
                      <td className="fw-600">{formatCycleLabel(c.cycle)}</td>
                      <td className="num">{c.count}</td>
                      <td className="num">{formatINR(c.monthlyEquivalent)}</td>
                      <td className="num fw-700">{formatINR(c.yearlyProjected)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
