import React from "react";

const STATUS_CLASS = {
  ACTIVE: "badge badge-success",
  PAUSED: "badge badge-warning",
  CANCELLED: "badge badge-danger",
  SENT: "badge badge-success",
  PENDING: "badge badge-info",
  SUCCESSFUL: "badge badge-success",
  FAILED: "badge badge-danger",
};

const LABEL_MAP = {
  SENT: "SENT",
  ACTIVE: "ACTIVE",
  PAUSED: "PAUSED",
  CANCELLED: "CANCELLED",
  PENDING: "PENDING",
  SUCCESSFUL: "SUCCESSFUL",
  FAILED: "FAILED",
};

export default function StatusBadge({ status }) {
  const normalized = (status || "").toUpperCase();
  const className = STATUS_CLASS[normalized] || "badge badge-neutral";
  return (
    <span className={className}>
      <span className="badge-dot" />
      {LABEL_MAP[normalized] || status || "—"}
    </span>
  );
}
