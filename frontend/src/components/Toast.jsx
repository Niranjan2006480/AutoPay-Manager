import React from "react";
import { AlertCircle, CheckCircle2, Info, X } from "lucide-react";

export default function Toast({ toast, onDismiss }) {
  if (!toast) return null;

  const variant = toast.type || "info";
  const Icon =
    variant === "success" ? CheckCircle2 : variant === "error" ? AlertCircle : Info;

  return (
    <div className={`toast toast-${variant}`} role="status" aria-live="polite">
      <Icon size={18} className="toast-icon" />
      <span className="toast-text">{toast.message}</span>
      <button
        type="button"
        className="toast-close"
        onClick={onDismiss}
        aria-label="Dismiss message"
      >
        <X size={15} />
      </button>
    </div>
  );
}
