import React from "react";
import { CheckCircle2, Clock, XCircle, AlertCircle } from "lucide-react";

// Small shared building blocks used across pages.

export const PageHeader = ({ eyebrow, title, description, actions }) => (
  <div className="flex flex-col sm:flex-row sm:items-end justify-between gap-4 mb-8">
    <div className="space-y-2">
      {eyebrow && <p className="eyebrow">{eyebrow}</p>}
      <h1 className="display text-3xl sm:text-4xl">{title}</h1>
      {description && <p className="text-muted max-w-2xl">{description}</p>}
    </div>
    {actions && <div className="flex flex-wrap gap-2">{actions}</div>}
  </div>
);

export const EmptyState = ({ icon: Icon, title, body, action }) => (
  <div className="card-flat border-dashed p-10 text-center space-y-3">
    {Icon && (
      <span className="mx-auto w-12 h-12 rounded-full bg-surface-2 text-muted flex items-center justify-center">
        <Icon className="w-6 h-6" />
      </span>
    )}
    <h2 className="text-lg font-bold">{title}</h2>
    {body && <p className="text-sm text-muted max-w-sm mx-auto">{body}</p>}
    {action && <div className="pt-2">{action}</div>}
  </div>
);

const STATUS = {
  CONFIRMED: { cls: "badge-success", Icon: CheckCircle2, label: "Confirmed" },
  PENDING: { cls: "badge-warning", Icon: Clock, label: "On hold" },
  CANCELLED: { cls: "badge-danger", Icon: XCircle, label: "Cancelled" },
  EXPIRED: { cls: "", Icon: AlertCircle, label: "Expired" },
};

export const StatusBadge = ({ status }) => {
  const s = STATUS[status?.toUpperCase()] || { cls: "", Icon: AlertCircle, label: status || "Unknown" };
  return (
    <span className={`badge ${s.cls}`}>
      <s.Icon className="w-3.5 h-3.5" aria-hidden="true" />
      {s.label}
    </span>
  );
};

const EVENT_STATUS = {
  UPCOMING: "badge-accent",
  ONGOING: "badge-highlight",
  COMPLETED: "",
  CANCELLED: "badge-danger",
};

// Pass eventDate to show "Ended" for events still marked upcoming whose date has passed
export const EventStatusBadge = ({ status, eventDate }) => {
  if (status === "UPCOMING" && eventDate && new Date(eventDate) < new Date()) {
    return <span className="badge" title="Date has passed; still marked upcoming">Ended</span>;
  }
  return (
    <span className={`badge ${EVENT_STATUS[status] ?? ""}`}>
      {status ? status.charAt(0) + status.slice(1).toLowerCase() : "Unknown"}
    </span>
  );
};

export const Stat = ({ label, value, hint }) => (
  <div className="card-flat p-5">
    <p className="eyebrow">{label}</p>
    <p className="display text-3xl mt-2 tabular-nums">{value}</p>
    {hint && <p className="text-xs text-muted mt-1">{hint}</p>}
  </div>
);
