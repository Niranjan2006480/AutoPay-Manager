import React, { useEffect, useState } from "react";
import { Link } from "react-router-dom";
import { AlertTriangle, ArrowRight, CheckCircle2, Lightbulb, RefreshCw, Sparkles } from "lucide-react";
import { api } from "../api/apiClient";
import StatusBadge from "../components/StatusBadge";
import { formatINR } from "../utils/formatters";

export default function InsightsPage({ onSessionExpired, showToast }) {
  const [insights, setInsights] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  const load = async () => {
    setLoading(true);
    setError("");
    try {
      const data = await api.getInsights();
      setInsights(Array.isArray(data) ? data : []);
    } catch (err) {
      if (err.status === 401) return onSessionExpired();
      setError(err.message || "Failed to generate insights");
      showToast(err.message || "Failed to generate insights", "error");
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
  }, []);

  return (
    <div>
      <div className="page-header">
        <div>
          <div className="page-eyebrow">
            <Sparkles size={14} /> Rule-Based Engine
          </div>
          <h1 className="page-title">Smart Subscription Insights</h1>
          <p className="page-subtitle">
            Actionable observations calculated directly from your live subscriptions, transactions, trials, and price history.
          </p>
        </div>
        <div className="header-actions">
          <button type="button" className="btn btn-secondary btn-pill" onClick={load} disabled={loading}>
            <RefreshCw size={15} />
            <span>Refresh Analysis</span>
          </button>
        </div>
      </div>

      {loading ? (
        <div className="card card-loading">
          <div className="spinner" />
          <div>Analyzing your subscription portfolio...</div>
        </div>
      ) : error ? (
        <div className="card">
          <div className="alert-banner alert-error">
            <AlertTriangle size={18} />
            <span>{error}</span>
          </div>
        </div>
      ) : insights.length === 0 ? (
        <div className="card empty-state">
          <div className="empty-icon">
            <CheckCircle2 size={24} />
          </div>
          <h3>Everything looks clean</h3>
          <p style={{ margin: 0, fontSize: "0.9rem" }}>
            No high-spend warnings, possible duplicates, expiring trials, or recent price hikes detected right now.
          </p>
        </div>
      ) : (
        <div style={{ display: "grid", gap: "1rem" }}>
          {insights.map((ins) => (
            <div className="card" key={ins.id} style={{ padding: "1.25rem 1.4rem" }}>
              <div style={{ display: "flex", justifyContent: "space-between", alignItems: "flex-start", gap: "1rem", flexWrap: "wrap" }}>
                <div style={{ display: "flex", gap: "0.85rem", flex: 1 }}>
                  <div
                    className="kpi-icon"
                    style={{
                      flexShrink: 0,
                      background:
                        ins.severity === "ALERT"
                          ? "var(--color-error-bg)"
                          : ins.severity === "WARNING"
                          ? "var(--color-warning-bg)"
                          : "var(--color-info-bg)",
                      color:
                        ins.severity === "ALERT"
                          ? "var(--color-error)"
                          : ins.severity === "WARNING"
                          ? "var(--color-warning-text)"
                          : "var(--color-info-text)",
                    }}
                  >
                    <Lightbulb size={18} />
                  </div>
                  <div>
                    <div style={{ display: "flex", alignItems: "center", gap: "0.6rem", flexWrap: "wrap", marginBottom: "0.35rem" }}>
                      <h3 className="card-title" style={{ margin: 0 }}>{ins.title}</h3>
                      <StatusBadge status={ins.severity} />
                      <span className="badge badge-neutral">{ins.type.replace(/_/g, " ")}</span>
                    </div>
                    <p className="text-secondary fs-md" style={{ margin: "0 0 0.45rem", lineHeight: 1.5 }}>
                      {ins.message}
                    </p>
                    <p className="fs-sm" style={{ margin: 0, color: "var(--brand-primary)" }}>
                      <strong>Recommendation:</strong> {ins.recommendation}
                    </p>
                  </div>
                </div>
                <div style={{ display: "flex", flexDirection: "column", alignItems: "flex-end", gap: "0.5rem" }}>
                  {ins.impactAmount !== null && ins.impactAmount !== undefined && (
                    <div className="summary-pill num">
                      <span>Est. impact:</span>
                      <strong>{formatINR(ins.impactAmount)}</strong>
                    </div>
                  )}
                  {ins.relatedAutopayId && (
                    <Link to={`/autopays/${ins.relatedAutopayId}`} className="btn btn-sm btn-secondary">
                      <span>View Subscription</span>
                      <ArrowRight size={13} />
                    </Link>
                  )}
                  {ins.relatedTrialId && (
                    <Link to="/trials" className="btn btn-sm btn-secondary">
                      <span>View Trials</span>
                      <ArrowRight size={13} />
                    </Link>
                  )}
                </div>
              </div>
            </div>
          ))}
        </div>
      )}
    </div>
  );
}
