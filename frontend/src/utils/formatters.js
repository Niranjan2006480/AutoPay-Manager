const formattersCache = new Map();

function getFormatter(currency = "INR") {
  const code = (currency || "INR").toUpperCase();
  if (!formattersCache.has(code)) {
    try {
      const locale = code === "INR" ? "en-IN" : "en-US";
      formattersCache.set(
        code,
        new Intl.NumberFormat(locale, {
          style: "currency",
          currency: code,
          minimumFractionDigits: 2,
          maximumFractionDigits: 2,
        })
      );
    } catch {
      formattersCache.set(
        code,
        new Intl.NumberFormat("en-IN", {
          style: "currency",
          currency: "INR",
          minimumFractionDigits: 2,
          maximumFractionDigits: 2,
        })
      );
    }
  }
  return formattersCache.get(code);
}

export const SUBSCRIPTION_CATEGORIES = [
  "Entertainment",
  "Utilities",
  "Cloud & SaaS",
  "Productivity",
  "Fitness & Health",
  "Finance & Insurance",
  "Telecom & Internet",
  "Education",
  "Food & Delivery",
  "Housing & Rent",
  "Shopping",
  "Other",
];

export const PAYMENT_METHODS = ["UPI", "Credit Card", "Debit Card", "Bank Account", "Other"];

export const BILLING_CYCLES = ["WEEKLY", "MONTHLY", "QUARTERLY", "HALF_YEARLY", "YEARLY", "CUSTOM"];

export const CURRENCIES = ["INR", "USD", "EUR", "GBP", "AUD", "CAD", "SGD"];

export const TIMEZONES = [
  "Asia/Kolkata",
  "UTC",
  "America/New_York",
  "America/Los_Angeles",
  "Europe/London",
  "Europe/Berlin",
  "Asia/Singapore",
  "Australia/Sydney",
];

export function formatCurrency(value, currency = "INR") {
  if (value === null || value === undefined || value === "") {
    return getFormatter(currency).format(0);
  }
  const num = Number(value);
  if (Number.isNaN(num)) {
    return getFormatter(currency).format(0);
  }
  return getFormatter(currency).format(num);
}

export function formatINR(value) {
  return formatCurrency(value, "INR");
}

/**
 * UI-only preview helper (authoritative calculations live in backend BillingCalculationService).
 */
export function toMonthlyEquivalent(amount, billingCycle, customIntervalDays = 30) {
  const num = Number(amount);
  if (Number.isNaN(num) || num <= 0) {
    return 0;
  }
  switch (billingCycle) {
    case "WEEKLY":
      return (num * 52) / 12;
    case "QUARTERLY":
      return num / 3;
    case "HALF_YEARLY":
      return num / 6;
    case "YEARLY":
      return num / 12;
    case "CUSTOM": {
      const days = Number(customIntervalDays) > 0 ? Number(customIntervalDays) : 30;
      return (num * 365) / (days * 12);
    }
    case "MONTHLY":
    default:
      return num;
  }
}

export function toYearlyEquivalent(amount, billingCycle, customIntervalDays = 30) {
  const num = Number(amount);
  if (Number.isNaN(num) || num <= 0) {
    return 0;
  }
  switch (billingCycle) {
    case "WEEKLY":
      return num * 52;
    case "QUARTERLY":
      return num * 4;
    case "HALF_YEARLY":
      return num * 2;
    case "YEARLY":
      return num;
    case "CUSTOM": {
      const days = Number(customIntervalDays) > 0 ? Number(customIntervalDays) : 30;
      return (num * 365) / days;
    }
    case "MONTHLY":
    default:
      return num * 12;
  }
}

export function formatCycleLabel(cycle, customIntervalDays) {
  switch (cycle) {
    case "WEEKLY":
      return "Weekly";
    case "MONTHLY":
      return "Monthly";
    case "QUARTERLY":
      return "Quarterly";
    case "HALF_YEARLY":
      return "Half-yearly";
    case "YEARLY":
      return "Yearly";
    case "CUSTOM":
      return customIntervalDays ? `Every ${customIntervalDays} days` : "Custom";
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

export function getTodayIsoDate() {
  const now = new Date();
  const year = now.getFullYear();
  const month = String(now.getMonth() + 1).padStart(2, "0");
  const day = String(now.getDate()).padStart(2, "0");
  return `${year}-${month}-${day}`;
}

export function previewReminderMilestones(nextPaymentDateIso, daysList = [7, 3, 1, 0]) {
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

  return daysList.map((daysBefore) => {
    const reminderDate = new Date(target);
    reminderDate.setDate(reminderDate.getDate() - daysBefore);
    const yyyy = reminderDate.getFullYear();
    const mm = String(reminderDate.getMonth() + 1).padStart(2, "0");
    const dd = String(reminderDate.getDate()).padStart(2, "0");
    const iso = `${yyyy}-${mm}-${dd}`;
    return {
      daysBefore,
      label: daysBefore === 0 ? "Payment day" : `${daysBefore} day(s) before`,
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
