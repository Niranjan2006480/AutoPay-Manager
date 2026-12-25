// Base URL points directly to Spring Boot in development (exercises CorsConfig + cookies).
// In production builds served under the same origin, an empty prefix uses relative /api/** URLs.
const API_BASE_URL =
  import.meta.env.VITE_API_BASE_URL ?? (import.meta.env.DEV ? "http://localhost:8080" : "");

// Keeps the latest session-bound CSRF token in memory (never placed in localStorage).
let cachedCsrfToken = null;
let csrfHeaderName = "X-CSRF-TOKEN";

export function setCsrfToken(token) {
  cachedCsrfToken = token || null;
}

export function clearCsrfToken() {
  cachedCsrfToken = null;
}

export class ApiError extends Error {
  constructor(message, status, validationErrors = null) {
    super(message);
    this.name = "ApiError";
    this.status = status;
    this.validationErrors = validationErrors;
  }
}

export async function fetchCsrfToken() {
  const response = await fetch(`${API_BASE_URL}/api/auth/csrf`, {
    method: "GET",
    credentials: "include",
    headers: { Accept: "application/json" },
  });

  if (!response.ok) {
    throw new ApiError("Failed to initialize security token", response.status);
  }

  const data = await response.json();
  cachedCsrfToken = data.csrfToken;
  if (data.headerName) {
    csrfHeaderName = data.headerName;
  }
  return cachedCsrfToken;
}

async function request(path, options = {}) {
  const method = (options.method || "GET").toUpperCase();
  const isStateChanging = ["POST", "PUT", "PATCH", "DELETE"].includes(method);

  if (isStateChanging && !cachedCsrfToken) {
    await fetchCsrfToken();
  }

  const headers = {
    Accept: "application/json",
    ...(options.body ? { "Content-Type": "application/json" } : {}),
    ...(options.headers || {}),
  };

  if (isStateChanging && cachedCsrfToken) {
    headers[csrfHeaderName] = cachedCsrfToken;
  }

  const response = await fetch(`${API_BASE_URL}${path}`, {
    method,
    credentials: "include",
    headers,
    body: options.body ? JSON.stringify(options.body) : undefined,
  });

  const text = await response.text();
  let data = null;
  if (text) {
    try {
      data = JSON.parse(text);
    } catch {
      data = { message: text };
    }
  }

  if (response.ok && data && typeof data.csrfToken === "string" && data.csrfToken) {
    cachedCsrfToken = data.csrfToken;
  }

  if (!response.ok) {
    const isCsrfError = response.status === 403 && data?.message?.includes("CSRF");
    if (isCsrfError && path.startsWith("/api/auth/") && !options._retried) {
      await fetchCsrfToken();
      return request(path, { ...options, _retried: true });
    }

    const message = data?.message || `Request failed with status ${response.status}`;
    throw new ApiError(message, response.status, data?.validationErrors || null);
  }

  return data;
}

function buildQuery(params = {}) {
  const sp = new URLSearchParams();
  Object.entries(params).forEach(([k, v]) => {
    if (v !== undefined && v !== null && v !== "" && v !== "ALL") {
      sp.set(k, String(v));
    }
  });
  const qs = sp.toString();
  return qs ? `?${qs}` : "";
}

async function downloadCsv(path, filename) {
  const response = await fetch(`${API_BASE_URL}${path}`, {
    method: "GET",
    credentials: "include",
    headers: { Accept: "text/csv" },
  });
  if (!response.ok) {
    throw new ApiError("Failed to export CSV", response.status);
  }
  const blob = await response.blob();
  const url = URL.createObjectURL(blob);
  const a = document.createElement("a");
  a.href = url;
  a.download = filename;
  document.body.appendChild(a);
  a.click();
  a.remove();
  URL.revokeObjectURL(url);
}

export const api = {
  // Auth endpoints
  getCsrf: () => fetchCsrfToken(),
  getAuthProviders: () => request("/api/auth/providers"),
  googleSignIn: (idToken) => request("/api/auth/google", { method: "POST", body: { idToken } }),
  getMyProviders: () => request("/api/auth/me/providers"),
  linkGoogleAccount: (idToken) => request("/api/auth/google/link", { method: "POST", body: { idToken } }),
  unlinkGoogleAccount: () => request("/api/auth/google/link", { method: "DELETE" }),
  register: (payload) => request("/api/auth/register", { method: "POST", body: payload }),
  login: (payload) => request("/api/auth/login", { method: "POST", body: payload }),
  logout: async () => {
    const res = await request("/api/auth/logout", { method: "POST" });
    clearCsrfToken();
    return res;
  },

  // Gmail OAuth & Subscription Discovery endpoints
  getGmailStatus: () => request("/api/integrations/gmail/status"),
  getGmailConnectUrl: () => request("/api/integrations/gmail/connect"),
  syncGmail: (daysBack) =>
    request("/api/integrations/gmail/sync", {
      method: "POST",
      body: daysBack ? { daysBack: Number(daysBack) } : {},
    }),
  disconnectGmail: (deleteDetections = false) =>
    request(`/api/integrations/gmail/disconnect?deleteDetections=${deleteDetections}`, { method: "POST" }),
  getGmailHistory: () => request("/api/integrations/gmail/history"),

  getDiscoverySummary: () => request("/api/discovery/summary"),
  getDetections: (params) => request(`/api/discovery/detections${buildQuery(params)}`),
  getDetectionById: (id) => request(`/api/discovery/detections/${id}`),
  updateDetection: (id, payload) => request(`/api/discovery/detections/${id}`, { method: "PUT", body: payload }),
  confirmDetection: (id, payload) => request(`/api/discovery/detections/${id}/confirm`, { method: "POST", body: payload || {} }),
  ignoreDetection: (id) => request(`/api/discovery/detections/${id}/ignore`, { method: "POST" }),

  // User profile & security endpoints
  getCurrentUser: () => request("/api/users/me"),
  updateProfile: (payload) => request("/api/users/me", { method: "PUT", body: payload }),
  changePassword: (payload) => request("/api/users/change-password", { method: "POST", body: payload }),

  // Preferences / settings endpoints
  getPreferences: () => request("/api/preferences"),
  updatePreferences: (payload) => request("/api/preferences", { method: "PUT", body: payload }),

  // Autopay / Subscription endpoints
  getDashboardSummary: () => request("/api/autopays/summary"),
  getAutopays: () => request("/api/autopays"),
  searchAutopays: (params) => request(`/api/autopays/search${buildQuery(params)}`),
  getAutopayById: (id) => request(`/api/autopays/${id}`),
  createAutopay: (payload) => request("/api/autopays", { method: "POST", body: payload }),
  updateAutopay: (id, payload) => request(`/api/autopays/${id}`, { method: "PUT", body: payload }),
  advanceAutopayCycle: (id, skipPastCycles = false) =>
    request(`/api/autopays/${id}/advance-cycle?skipPastCycles=${skipPastCycles}`, { method: "POST" }),
  pauseAutopay: (id) => request(`/api/autopays/${id}/pause`, { method: "PATCH" }),
  resumeAutopay: (id) => request(`/api/autopays/${id}/resume`, { method: "PATCH" }),
  cancelAutopay: (id) => request(`/api/autopays/${id}`, { method: "DELETE" }),

  // Price history endpoints
  getPriceHistoryByAutopay: (id) => request(`/api/autopays/${id}/price-history`),
  getAllPriceHistory: () => request("/api/price-history"),

  // Transaction endpoints
  getAllTransactions: () => request("/api/transactions"),
  searchTransactions: (params) => request(`/api/transactions/search${buildQuery(params)}`),
  getTransactionSummary: (params) => request(`/api/transactions/summary${buildQuery(params)}`),
  exportTransactionsCsv: (params) =>
    downloadCsv(`/api/transactions/export${buildQuery(params)}`, "autopay-transactions.csv"),
  getTransactionsByAutopay: (autopayId) => request(`/api/transactions/autopay/${autopayId}`),
  createTransaction: (payload) => request("/api/transactions", { method: "POST", body: payload }),
  updateTransaction: (id, payload) => request(`/api/transactions/${id}`, { method: "PUT", body: payload }),

  // Reminder endpoints
  getReminders: () => request("/api/reminders"),
  getRemindersByAutopay: (autopayId) => request(`/api/reminders/autopay/${autopayId}`),
  markReminderSent: (id) => request(`/api/reminders/${id}/sent`, { method: "PATCH" }),
  cancelReminder: (id) => request(`/api/reminders/${id}/cancel`, { method: "PATCH" }),
  markReminderRead: (id) => request(`/api/reminders/${id}/read`, { method: "PATCH" }),
  markReminderUnread: (id) => request(`/api/reminders/${id}/unread`, { method: "PATCH" }),
  snoozeReminder: (id, payload) => request(`/api/reminders/${id}/snooze`, { method: "PATCH", body: payload }),
  dismissReminder: (id) => request(`/api/reminders/${id}/dismiss`, { method: "PATCH" }),

  // In-app Notification endpoints
  getNotifications: (unreadOnly = false) => request(`/api/notifications?unreadOnly=${unreadOnly}`),
  getUnreadNotificationsCount: () => request("/api/notifications/unread-count"),
  markNotificationRead: (id) => request(`/api/notifications/${id}/read`, { method: "PATCH" }),
  markAllNotificationsRead: () => request("/api/notifications/read-all", { method: "PATCH" }),
  dismissNotification: (id) => request(`/api/notifications/${id}/dismiss`, { method: "PATCH" }),

  // Free Trial endpoints
  getTrials: (status) => request(`/api/trials${buildQuery({ status })}`),
  getTrialById: (id) => request(`/api/trials/${id}`),
  createTrial: (payload) => request("/api/trials", { method: "POST", body: payload }),
  updateTrial: (id, payload) => request(`/api/trials/${id}`, { method: "PUT", body: payload }),
  markTrialExpired: (id) => request(`/api/trials/${id}/expire`, { method: "PATCH" }),
  cancelTrial: (id) => request(`/api/trials/${id}`, { method: "DELETE" }),
  convertTrial: (id) => request(`/api/trials/${id}/convert`, { method: "POST" }),

  // Analytics & Calendar endpoints
  getDashboardAnalytics: () => request("/api/analytics/dashboard"),
  getCalendarEvents: (year, month) => request(`/api/analytics/calendar?year=${year}&month=${month}`),

  // Insights endpoint
  getInsights: () => request("/api/insights"),
};
