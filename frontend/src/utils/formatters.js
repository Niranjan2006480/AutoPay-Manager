const inrFormatter = new Intl.NumberFormat("en-IN", {
  style: "currency",
  currency: "INR",
  minimumFractionDigits: 2,
  maximumFractionDigits: 2,
});

/**
 * Formats stored numeric amounts in Indian Rupees (₹) without changing backend values.
 */
export function formatINR(value) {
  if (value === null || value === undefined || value === "") {
    return "₹0.00";
  }
  const num = Number(value);
  if (Number.isNaN(num)) {
    return "₹0.00";
  }
  return inrFormatter.format(num);
}

/**
 * Computes the monthly equivalent cost matching AutopayService.calculateMonthlyRecurringTotal.
 */
export function toMonthlyEquivalent(amount, billingCycle) {
  const num = Number(amount);
  if (Number.isNaN(num) || num <= 0) {
    return 0;
  }
  switch (billingCycle) {
    case "WEEKLY":
      return (num * 52) / 12;
    case "QUARTERLY":
      return num / 3;
    case "YEARLY":
      return num / 12;
    case "MONTHLY":
    default:
      return num;
  }
}

export function formatCycleLabel(cycle) {
  switch (cycle) {
    case "WEEKLY":
      return "Weekly";
    case "MONTHLY":
      return "Monthly";
    case "QUARTERLY":
      return "Quarterly";
    case "YEARLY":
      return "Yearly";
    default:
      return cycle || "-";
  }
}

export function formatDateDisplay(isoDate) {
  if (!isoDate) {
    return "—";
  }
  const parts = String(isoDate).split("T")[0].split("-");
  if (parts.length !== 3) {
    return isoDate;
  }
  const dateObj = new Date(Number(parts[0]), Number(parts[1]) - 1, Number(parts[2]));
  if (Number.isNaN(dateObj.getTime())) {
    return isoDate;
  }
  return dateObj.toLocaleDateString("en-IN", {
    day: "2-digit",
    month: "short",
    year: "numeric",
  });
}

export function formatMonthLabel(yyyyMm) {
  if (!yyyyMm || !yyyyMm.includes("-")) return yyyyMm || "";
  const [yearStr, monthStr] = yyyyMm.split("-");
  const dateObj = new Date(Number(yearStr), Number(monthStr) - 1, 1);
  if (Number.isNaN(dateObj.getTime())) return yyyyMm;
  return dateObj.toLocaleDateString("en-IN", { month: "short", year: "2-digit" });
}

export function getTodayIsoDate() {
  const now = new Date();
  const year = now.getFullYear();
  const month = String(now.getMonth() + 1).padStart(2, "0");
  const day = String(now.getDate()).padStart(2, "0");
  return `${year}-${month}-${day}`;
}

export function getDaysUntilDate(isoDate) {
  if (!isoDate) return null;
  const parts = String(isoDate).split("T")[0].split("-");
  if (parts.length !== 3) return null;
  const target = new Date(Number(parts[0]), Number(parts[1]) - 1, Number(parts[2]));
  if (Number.isNaN(target.getTime())) return null;
  const today = new Date();
  today.setHours(0, 0, 0, 0);
  target.setHours(0, 0, 0, 0);
  return Math.round((target.getTime() - today.getTime()) / (1000 * 60 * 60 * 24));
}

export function formatDueBadge(isoDate) {
  const days = getDaysUntilDate(isoDate);
  if (days === null) return null;
  if (days < 0) return { label: `Overdue ${Math.abs(days)}d`, tone: "danger" };
  if (days === 0) return { label: "Due Today", tone: "warning" };
  if (days === 1) return { label: "Tomorrow", tone: "warning" };
  if (days <= 7) return { label: `In ${days} days`, tone: "info" };
  return { label: `In ${days} days`, tone: "neutral" };
}

/**
 * Computes the 3 reminder milestone dates (7 days before, 1 day before, and Payment Day)
 * matching backend reminder scheduling rules for UI preview.
 */
export function previewReminderMilestones(nextPaymentDateIso) {
  if (!nextPaymentDateIso) {
    return [];
  }
  const parts = nextPaymentDateIso.split("-");
  if (parts.length !== 3) {
    return [];
  }
  const target = new Date(Number(parts[0]), Number(parts[1]) - 1, Number(parts[2]));
  const today = new Date();
  today.setHours(0, 0, 0, 0);

  const offsets = [
    { daysBefore: 7, label: "7 days before" },
    { daysBefore: 1, label: "1 day before" },
    { daysBefore: 0, label: "Payment day" },
  ];

  return offsets.map((item) => {
    const reminderDate = new Date(target);
    reminderDate.setDate(reminderDate.getDate() - item.daysBefore);
    const yyyy = reminderDate.getFullYear();
    const mm = String(reminderDate.getMonth() + 1).padStart(2, "0");
    const dd = String(reminderDate.getDate()).padStart(2, "0");
    const iso = `${yyyy}-${mm}-${dd}`;
    return {
      ...item,
      dateIso: iso,
      isPast: reminderDate < today,
    };
  });
}

export function generateTransactionReference() {
  const now = new Date();
  const y = now.getFullYear();
  const m = String(now.getMonth() + 1).padStart(2, "0");
  const d = String(now.getDate()).padStart(2, "0");
  const rand = Math.floor(1000 + Math.random() * 9000);
  return `TXN-${y}${m}${d}-${rand}`;
}

function escapeCsvCell(value) {
  const raw = value === null || value === undefined ? "" : String(value);
  const safe = /^[=+\-@\t\r]/.test(raw) ? `'${raw}` : raw;
  return `"${safe.replace(/"/g, '""')}"`;
}

export function exportTransactionsCsv(transactions) {
  if (!Array.isArray(transactions) || transactions.length === 0) {
    return;
  }
  const headers = ["Reference ID", "Merchant", "Mandate ID", "Amount (INR)", "Date", "Status"];
  const rows = transactions.map((tx) => [
    escapeCsvCell(tx.transactionReference),
    escapeCsvCell(tx.merchantName),
    escapeCsvCell(tx.autopayId),
    escapeCsvCell(Number(tx.amount || 0).toFixed(2)),
    escapeCsvCell(tx.transactionDate || ""),
    escapeCsvCell(tx.transactionStatus || ""),
  ]);
  const csvContent = [headers.map(escapeCsvCell).join(","), ...rows.map((r) => r.join(","))].join(
    "\r\n"
  );
  const blob = new Blob([csvContent], { type: "text/csv;charset=utf-8;" });
  const url = URL.createObjectURL(blob);
  const link = document.createElement("a");
  link.href = url;
  link.download = `autopay-transactions-${getTodayIsoDate()}.csv`;
  document.body.appendChild(link);
  link.click();
  document.body.removeChild(link);
  URL.revokeObjectURL(url);
}
