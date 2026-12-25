import React from "react";

const STATUS_CLASS = {
  ACTIVE: "badge badge-success",
  PAUSED: "badge badge-warning",
  CANCELLED: "badge badge-danger",
  SENT: "badge badge-success",
  PENDING: "badge badge-info",
  SNOOZED: "badge badge-warning",
  DISMISSED: "badge badge-neutral",
  SUCCESSFUL: "badge badge-success",
  FAILED: "badge badge-danger",
  REFUNDED: "badge badge-warning",
  EXPIRED: "badge badge-danger",
  CONVERTED: "badge badge-success",
  OVERDUE: "badge badge-danger",
  PROJECTED: "badge badge-neutral",
  MANUAL: "badge badge-info",
  ALERT: "badge badge-danger",
  WARNING: "badge badge-warning",
  INFO: "badge badge-info",
};

export default function StatusBadge({ status, label }) {
  const normalized = (status || "").toUpperCase();
  const className = STATUS_CLASS[normalized] || "badge badge-neutral";
  return (
    <span className={className}>
      <span className="badge-dot" />
      {label || normalized || "—"}
    </span>
  );
}
