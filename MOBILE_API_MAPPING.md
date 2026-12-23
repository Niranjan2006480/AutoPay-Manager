# AutoPay Manager — Mobile API Endpoint Mapping

Every API call in the Flutter app maps 1:1 to an existing Spring Boot endpoint under `/api/**`. No backend routes were added, renamed, or modified.

**Security requirements on all endpoints:**
- **Session cookie:** `JSESSIONID` managed automatically by `PersistCookieJar` + `CookieManager`.
- **CSRF header:** `X-CSRF-TOKEN` attached automatically by `ApiService` on every `POST`, `PUT`, `PATCH`, and `DELETE`.

---

## 1. Authentication & Security (`/api/auth`)

| Flutter Method | HTTP | Endpoint | Auth | CSRF | Request Body | Response Model |
|---|---|---|---|---|---|---|
| `AuthService.initializeCsrf()` | `GET` | `/api/auth/csrf` | Public | No | — | `{ csrfToken, headerName }` |
| `AuthService.register(...)` | `POST` | `/api/auth/register` | Public | Yes | `{ fullName, email, password }` | `AuthResponseModel` (rotates CSRF) |
| `AuthService.login(...)` | `POST` | `/api/auth/login` | Public | Yes | `{ email, password }` | `AuthResponseModel` (rotates CSRF) |
| `AuthService.logout()` | `POST` | `/api/auth/logout` | Session | Yes | — | `{ message }` (clears local cookies + CSRF) |

---

## 2. User Profile (`/api/users`)

| Flutter Method | HTTP | Endpoint | Auth | CSRF | Request Body | Response Model |
|---|---|---|---|---|---|---|
| `AuthService.getCurrentUser()` | `GET` | `/api/users/me` | Required | No | — | `UserModel` |
| `AuthService.updateProfile(...)` | `PUT` | `/api/users/me` | Required | Yes | `{ fullName }` | `UserModel` |

*Note: Email and password cannot be changed via `PUT /api/users/me`.*

---

## 3. Autopay Mandates (`/api/autopays`)

| Flutter Method | HTTP | Endpoint | Auth | CSRF | Request Body | Response Model |
|---|---|---|---|---|---|---|
| `SubscriptionService.getDashboardSummary()` | `GET` | `/api/autopays/summary` | Required | No | — | `AutopaySummaryModel` |
| `SubscriptionService.getAutopays()` | `GET` | `/api/autopays` | Required | No | — | `List<SubscriptionModel>` |
| `SubscriptionService.getAutopayById(id)` | `GET` | `/api/autopays/{id}` | Required | No | — | `SubscriptionModel` |
| `SubscriptionService.createAutopay(payload)` | `POST` | `/api/autopays` | Required | Yes | `payload.toCreateJson()` | `SubscriptionModel` (`201`) |
| `SubscriptionService.updateAutopay(id, payload)` | `PUT` | `/api/autopays/{id}` | Required | Yes | `payload.toUpdateJson()` | `SubscriptionModel` |
| `SubscriptionService.pauseAutopay(id)` | `PATCH` | `/api/autopays/{id}/pause` | Required | Yes | — | `SubscriptionModel` |
| `SubscriptionService.resumeAutopay(id)` | `PATCH` | `/api/autopays/{id}/resume` | Required | Yes | — | `SubscriptionModel` |
| `SubscriptionService.cancelAutopay(id)` | `DELETE` | `/api/autopays/{id}` | Required | Yes | — | `SubscriptionModel` (permanent `CANCELLED`) |

---

## 4. Payment Transactions (`/api/transactions`)

| Flutter Method | HTTP | Endpoint | Auth | CSRF | Request Body | Response Model |
|---|---|---|---|---|---|---|
| `PaymentService.getAllTransactions()` | `GET` | `/api/transactions` | Required | No | — | `List<PaymentModel>` |
| `PaymentService.getTransactionsByAutopay(id)` | `GET` | `/api/transactions/autopay/{autopayId}` | Required | No | — | `List<PaymentModel>` |
| `PaymentService.getTransactionById(id)` | `GET` | `/api/transactions/{transactionId}` | Required | No | — | `PaymentModel` |
| `PaymentService.createTransaction(payload)` | `POST` | `/api/transactions` | Required | Yes | `payload.toJson()` | `PaymentModel` (`201`) |

*Business rule preserved: On `SUCCESSFUL`, the backend updates only `autopay.lastPaymentDate` and leaves `nextPaymentDate` unchanged.*

---

## 5. Payment Reminders (`/api/reminders`)

| Flutter Method | HTTP | Endpoint | Auth | CSRF | Request Body | Response Model |
|---|---|---|---|---|---|---|
| `NotificationService.getReminders()` | `GET` | `/api/reminders` | Required | No | — | `List<NotificationModel>` |
| `NotificationService.getRemindersByAutopay(id)` | `GET` | `/api/reminders/autopay/{autopayId}` | Required | No | — | `List<NotificationModel>` |
| `NotificationService.markReminderSent(id)` | `PATCH` | `/api/reminders/{id}/sent` | Required | Yes | — | `NotificationModel` |
| `NotificationService.cancelReminder(id)` | `PATCH` | `/api/reminders/{id}/cancel` | Required | Yes | — | `NotificationModel` |

---

## 6. Screen-to-API Usage Matrix

| Screen | Endpoints Used |
|---|---|
| `SplashScreen` | `GET /api/users/me`, `GET /api/auth/csrf` |
| `LoginScreen` | `POST /api/auth/login` |
| `RegisterScreen` | `POST /api/auth/register` |
| `ForgotPasswordScreen` | None (informational notice — missing backend API) |
| `DashboardScreen` | `GET /api/autopays/summary`, `GET /api/autopays`, `GET /api/transactions` |
| `AutopaysListScreen` | `GET /api/autopays` |
| `AutopayDetailScreen` | `GET /api/autopays/{id}`, `GET /api/transactions/autopay/{id}`, `GET /api/reminders/autopay/{id}`, `PATCH .../pause`, `PATCH .../resume`, `DELETE /api/autopays/{id}`, `POST /api/transactions` |
| `AddEditAutopayScreen` | `POST /api/autopays` or `PUT /api/autopays/{id}` |
| `PaymentHistoryScreen` | `GET /api/transactions`, `GET /api/transactions/autopay/{autopayId}`, `GET /api/autopays`, `POST /api/transactions` |
| `RecurringCalendarScreen` | `GET /api/autopays`, `GET /api/reminders` |
| `RemindersScreen` | `GET /api/reminders`, `PATCH .../sent`, `PATCH .../cancel` |
| `ProfileScreen` | `GET /api/users/me`, `PUT /api/users/me`, `POST /api/auth/logout` |
| `SettingsScreen` | `POST /api/auth/logout` (otherwise read-only info) |

---

## 7. Unsupported Features (Missing Backend APIs)

| Feature | Status |
|---|---|
| Forgot Password / Password Reset | Not implemented in backend — honest notice screen displayed |
| Change Password / Email update | Not implemented in backend |
| Account deletion | Not implemented in backend |
| File / receipt uploads | Not implemented in backend |
| Push notifications (FCM / APNs) | Not implemented in backend (9:00 AM IST scheduler updates DB status only) |
| Server-side pagination | Not implemented in backend |
