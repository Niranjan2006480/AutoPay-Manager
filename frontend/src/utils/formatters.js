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
  // Handle YYYY-MM-DD cleanly without timezone shift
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

export function getTodayIsoDate() {
  const now = new Date();
  const year = now.getFullYear();
  const month = String(now.getMonth() + 1).padStart(2, "0");
  const day = String(now.getDate()).padStart(2, "0");
  return `${year}-${month}-${day}`;
}

/**
 * Computes the 3 reminder milestone dates (7 days before, 1 day before, and Payment Day)
 * matching ReminderService.createDefaultReminders rules for UI preview.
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
