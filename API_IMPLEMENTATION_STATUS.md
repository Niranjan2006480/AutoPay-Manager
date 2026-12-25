# AutoPay-Manager — API Implementation Status

**Auth Mechanism:** `JSESSIONID` HttpOnly cookie + `X-CSRF-TOKEN` header on all state-changing requests (`POST`, `PUT`, `PATCH`, `DELETE`).  
**Error Format:** Standardized `ErrorResponse` JSON (`timestamp`, `status`, `error`, `message`, `path`, `validationErrors`).  
**Existing Mobile API Compatibility:** All routes documented in `MOBILE_API_MAPPING.md` are preserved unchanged in signature and behavior.

---

## 1. Existing APIs (Preserved)

| Method | Endpoint | Auth | Status |
|---|---|---|---|
| `GET` | `/api/auth/csrf` | Public | Fully implemented |
| `POST` | `/api/auth/register` | Public + CSRF | Fully implemented |
| `POST` | `/api/auth/login` | Public + CSRF | Fully implemented |
| `POST` | `/api/auth/logout` | Session + CSRF | Fully implemented |
| `GET` | `/api/users/me` | Required | Fully implemented |
| `PUT` | `/api/users/me` | Required + CSRF | Fully implemented |
| `POST` | `/api/autopays` | Required + CSRF | Fully implemented (extended with optional new fields) |
| `GET` | `/api/autopays` | Required | Fully implemented |
| `GET` | `/api/autopays/summary` | Required | Fully implemented (extended with additional real metrics) |
| `GET` | `/api/autopays/{id}` | Required | Fully implemented |
| `PUT` | `/api/autopays/{id}` | Required + CSRF | Fully implemented (auto-records price history on amount change) |
| `PATCH` | `/api/autopays/{id}/pause` | Required + CSRF | Fully implemented |
| `PATCH` | `/api/autopays/{id}/resume` | Required + CSRF | Fully implemented |
| `DELETE` | `/api/autopays/{id}` | Required + CSRF | Fully implemented (soft-cancel preserving history) |
| `GET` | `/api/transactions` | Required | Fully implemented |
| `POST` | `/api/transactions` | Required + CSRF | Fully implemented (extended with optional new fields) |
| `GET` | `/api/transactions/autopay/{autopayId}` | Required | Fully implemented |
| `GET` | `/api/transactions/{transactionId}` | Required | Fully implemented |
| `GET` | `/api/reminders` | Required | Fully implemented |
| `GET` | `/api/reminders/autopay/{autopayId}` | Required | Fully implemented |
| `PATCH` | `/api/reminders/{id}/sent` | Required + CSRF | Fully implemented |
| `PATCH` | `/api/reminders/{id}/cancel` | Required + CSRF | Fully implemented |

## 2. Newly Implemented APIs (Completed)

| Module | Method | Endpoint | Status | Purpose |
|---|---|---|---|---|
| Security | `POST` | `/api/users/change-password` | Implemented | Verify current password & update BCrypt hash |
| Preferences | `GET` / `PUT` | `/api/preferences` | Implemented | Reminder intervals, timezone, currency, spend threshold |
| Subscriptions | `GET` | `/api/autopays/search` | Implemented | Search, category/status filter, sort, pagination |
| Subscriptions | `POST` | `/api/autopays/{id}/advance-cycle` | Implemented | Explicitly advance next billing date using `BillingCalculationService` |
| Price History | `GET` | `/api/autopays/{id}/price-history` | Implemented | Price history timeline & annual impact for a subscription |
| Price History | `GET` | `/api/price-history` | Implemented | All price changes for current user |
| Reminders | `PATCH` | `/api/reminders/{id}/read` | Implemented | Mark reminder as read |
| Reminders | `PATCH` | `/api/reminders/{id}/unread` | Implemented | Mark reminder as unread |
| Reminders | `PATCH` | `/api/reminders/{id}/snooze` | Implemented | Snooze reminder until a date or for N days |
| Reminders | `PATCH` | `/api/reminders/{id}/dismiss` | Implemented | Dismiss reminder |
| Notifications | `GET` | `/api/notifications` | Implemented | User in-app notification inbox (supports `unreadOnly`) |
| Notifications | `GET` | `/api/notifications/unread-count` | Implemented | Unread notification badge count |
| Notifications | `PATCH` | `/api/notifications/{id}/read` | Implemented | Mark notification read |
| Notifications | `PATCH` | `/api/notifications/read-all` | Implemented | Mark all notifications read |
| Notifications | `PATCH` | `/api/notifications/{id}/dismiss` | Implemented | Dismiss notification |
| Transactions | `PUT` | `/api/transactions/{id}` | Implemented | Edit permitted transaction fields |
| Transactions | `GET` | `/api/transactions/search` | Implemented | Filter by status, merchant, autopay, date range + pagination |
| Transactions | `GET` | `/api/transactions/summary` | Implemented | Monthly transaction summary |
| Transactions | `GET` | `/api/transactions/export` | Implemented | Safe CSV export with formula-injection neutralization |
| Trials | `GET` / `POST` | `/api/trials` | Implemented | List & create free trials |
| Trials | `GET` / `PUT` / `DELETE` | `/api/trials/{id}` | Implemented | View, update, cancel free trial (honest status tracking) |
| Trials | `PATCH` | `/api/trials/{id}/expire` | Implemented | Mark trial expired |
| Trials | `POST` | `/api/trials/{id}/convert` | Implemented | Convert free trial into paid `Autopay` |
| Analytics | `GET` | `/api/analytics/dashboard` | Implemented | Full dashboard metrics & 4 chart datasets |
| Analytics | `GET` | `/api/analytics/calendar` | Implemented | Month payment/reminder/trial calendar events |
| Insights | `GET` | `/api/insights` | Implemented | Rule-based smart subscription insights |
| Google Sign-In | `GET` | `/api/auth/providers` | Implemented | Public non-secret auth provider capabilities |
| Google Sign-In | `POST` | `/api/auth/google` | Implemented | Verify Google ID token (`sub`) & start session (no auto-merge on email) |
| Google Sign-In | `GET` | `/api/auth/me/providers` | Implemented | Linked identity providers for authenticated user |
| Google Sign-In | `POST` | `/api/auth/google/link` | Implemented | Explicitly link Google `sub` to authenticated account |
| Google Sign-In | `DELETE` | `/api/auth/google/link` | Implemented | Unlink Google (only if password login enabled) |
| Gmail OAuth | `GET` | `/api/integrations/gmail/connect` | Implemented | Initiate separate `gmail.readonly` OAuth with CSPRNG state |
| Gmail OAuth | `GET` | `/api/integrations/gmail/callback` | Implemented | Validate state, exchange code, store AES-256-GCM encrypted tokens |
| Gmail OAuth | `GET` | `/api/integrations/gmail/status` | Implemented | Safe connection status (never exposes tokens) |
| Gmail OAuth | `POST` | `/api/integrations/gmail/sync` | Implemented | Trigger incremental/keyword Gmail sync with duplicate guard |
| Gmail OAuth | `POST` | `/api/integrations/gmail/disconnect` | Implemented | Revoke token, clear credentials, optional detection deletion |
| Gmail OAuth | `GET` | `/api/integrations/gmail/history` | Implemented | Last 20 sync audit history rows |
| Discovery | `GET` | `/api/discovery/summary` | Implemented | Pending/confirmed/ignored detection counts |
| Discovery | `GET` | `/api/discovery/detections` | Implemented | List detections filtered by status/query |
| Discovery | `GET` | `/api/discovery/detections/{id}` | Implemented | Detection detail with supporting evidence |
| Discovery | `PUT` | `/api/discovery/detections/{id}` | Implemented | Edit extracted fields before confirmation |
| Discovery | `POST` | `/api/discovery/detections/{id}/confirm` | Implemented | Confirm & create Autopay (with duplicate check) |
| Discovery | `POST` | `/api/discovery/detections/{id}/ignore` | Implemented | Mark detection ignored |
