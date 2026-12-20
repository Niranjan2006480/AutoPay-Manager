import React from "react";

export default function EmptyState({ icon: Icon, title, description, action = null, compact = false }) {
  return (
    <div className={`empty-state ${compact ? "empty-state-compact" : ""}`}>
      {Icon && (
        <div className="empty-icon">
          <Icon size={compact ? 20 : 24} strokeWidth={1.9} />
        </div>
      )}
      <h3 className="empty-title">{title}</h3>
      {description && <p className="empty-description">{description}</p>}
      {action && <div className="empty-action">{action}</div>}
    </div>
  );
}
