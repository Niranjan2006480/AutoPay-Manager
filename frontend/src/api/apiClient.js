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

/**
 * Custom Error subclass carrying the HTTP status and validationErrors map from GlobalExceptionHandler.
 */
export class ApiError extends Error {
  constructor(message, status, validationErrors = null) {
    super(message);
    this.name = "ApiError";
    this.status = status;
    this.validationErrors = validationErrors;
  }
}

/**
 * Fetches or initializes the HttpSession + X-CSRF-TOKEN required before any POST/PUT/PATCH/DELETE.
 */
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

/**
 * Core HTTP request helper that attaches JSESSIONID cookie credentials and X-CSRF-TOKEN.
 */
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
    credentials: "include", // Always send HttpOnly JSESSIONID cookie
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

  // Rotate local token if AuthController returned a fresh csrfToken on login or registration.
  if (response.ok && data && typeof data.csrfToken === "string" && data.csrfToken) {
    cachedCsrfToken = data.csrfToken;
  }

  if (!response.ok) {
    // If an anonymous auth form hits a stale CSRF token after server restart, refresh token once cleanly.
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

export const api = {
  // Auth endpoints
  getCsrf: () => fetchCsrfToken(),
  register: (payload) => request("/api/auth/register", { method: "POST", body: payload }),
  login: (payload) => request("/api/auth/login", { method: "POST", body: payload }),
  logout: async () => {
    const res = await request("/api/auth/logout", { method: "POST" });
    clearCsrfToken();
    return res;
  },

  // User profile endpoints
  getCurrentUser: () => request("/api/users/me"),
  updateProfile: (payload) => request("/api/users/me", { method: "PUT", body: payload }),

  // Autopay endpoints
  getDashboardSummary: () => request("/api/autopays/summary"),
  getAutopays: () => request("/api/autopays"),
  getAutopayById: (id) => request(`/api/autopays/${id}`),
  createAutopay: (payload) => request("/api/autopays", { method: "POST", body: payload }),
  updateAutopay: (id, payload) => request(`/api/autopays/${id}`, { method: "PUT", body: payload }),
  pauseAutopay: (id) => request(`/api/autopays/${id}/pause`, { method: "PATCH" }),
  resumeAutopay: (id) => request(`/api/autopays/${id}/resume`, { method: "PATCH" }),
  cancelAutopay: (id) => request(`/api/autopays/${id}`, { method: "DELETE" }),

  // Transaction endpoints
  getAllTransactions: () => request("/api/transactions"),
  getTransactionsByAutopay: (autopayId) => request(`/api/transactions/autopay/${autopayId}`),
  createTransaction: (payload) => request("/api/transactions", { method: "POST", body: payload }),

  // Reminder endpoints
  getReminders: () => request("/api/reminders"),
  getRemindersByAutopay: (autopayId) => request(`/api/reminders/autopay/${autopayId}`),
  markReminderSent: (id) => request(`/api/reminders/${id}/sent`, { method: "PATCH" }),
  cancelReminder: (id) => request(`/api/reminders/${id}/cancel`, { method: "PATCH" }),
};
