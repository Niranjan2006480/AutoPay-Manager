# AutoPay Manager — Mobile Application Analysis & Implementation Plan

> **Document Purpose:** Mandatory Phase 1 repository inspection for building a native Android Flutter application backed by the **existing** AutoPay Manager Spring Boot backend and MySQL database. No production backend or React frontend code has been modified.

---

## 1. Executive Summary & Environment Snapshot

AutoPay Manager is a recurring payment / mandate tracking platform (**Indian Rupee — ₹ / INR**) built with a **Spring Boot 3.3.5 (Java 17)** REST backend, **MySQL 8** database, and **React 18 + Vite 5** web frontend. It uses **server-side `HttpSession` cookies (`JSESSIONID`) paired with session-bound `X-CSRF-TOKEN` validation** (no JWT).

Because every core feature (Auth, User Profile, Autopays CRUD & lifecycle, Payment Transactions, Reminders, Dashboard Summary) is already exposed through clean, ownership-checked REST APIs, the Flutter app can share the **exact same backend and database** with full web ↔ mobile synchronization and zero duplicated business logic.

### Local Development Environment (Observed)

| Tool / Component | Status | Details |
|---|---|---|
| **Flutter SDK** | Installed | `3.47.1` (`stable`), `C:\flutter\bin\flutter.bat` |
| **Dart SDK** | Installed | `3.13.1` |
| **Android `adb`** | Installed | `C:\Users\anike\AppData\Local\Android\Sdk\platform-tools\adb.exe` |
| **Java JDK** | Installed | Microsoft OpenJDK `17.0.20` |
| **Docker** | Installed | Docker Desktop (`docker compose` configured for MySQL + Backend + Frontend) |
| **Node.js / npm** | Installed | Available (`frontend/node_modules` not yet installed) |
| **Maven (`mvn`)** | Not on `PATH` | No `mvnw` wrapper in repo (Docker builds backend with Maven 3.9 image) |
| **Local `mysql` CLI** | Not on `PATH` | MySQL 8 available via `docker-compose.yml` on host port `3307` |

---

## 2. Existing System Architecture

```mermaid
flowchart LR
    React["React 18 Web App (Vite / Nginx :3001)"]
    Flutter["Flutter Android App (Planned: mobile/)"]
    API["Spring Boot 3.3.5 REST API (:8090 / Docker :8080)"]
    Scheduler["ReminderScheduler (Daily 9:00 AM IST)"]
    DB[("MySQL 8: autopay_manager (:3306 / Docker :3307)")]

    React -- "REST + JSESSIONID + X-CSRF-TOKEN" --> API
    Flutter -- "REST + JSESSIONID + X-CSRF-TOKEN" --> API
    API --> DB
    Scheduler --> DB
```

### Runtime Configurations

- **Docker Compose ([docker-compose.yml](file:///c:/Users/anike/Projects/Super-30/AutoPay-Manager/docker-compose.yml)):**
  - `mysql`: `mysql:8.0`, DB `autopay_manager`, credentials `root`/`root`, mapped `3307:3306`.
  - `backend`: builds [Dockerfile](file:///c:/Users/anike/Projects/Super-30/AutoPay-Manager/Dockerfile) (Maven 3.9 + Temurin 17), mapped **`8080:8090`**, `SPRING_JPA_HIBERNATE_DDL_AUTO=update`, `CORS_ALLOWED_ORIGINS=http://localhost:3001`.
  - `frontend`: builds [frontend/Dockerfile](file:///c:/Users/anike/Projects/Super-30/AutoPay-Manager/frontend/Dockerfile) (Nginx serving SPA + proxying `/api/` → `http://backend:8090/api/`), mapped `3001:80`.
- **Spring Boot Dev ([application.properties](file:///c:/Users/anike/Projects/Super-30/AutoPay-Manager/src/main/resources/application.properties)):**
  - `server.port=8090` (binds all interfaces by default).
  - `server.servlet.session.timeout=30m`, `tracking-modes=cookie`, `http-only=true`, `same-site=lax` (`secure` not set in dev → works over HTTP locally).
  - `spring.jpa.open-in-view=false`, `spring.jpa.hibernate.ddl-auto=update`.
  - `app.cors.allowed-origins=${CORS_ALLOWED_ORIGINS:http://localhost:5173}`.
- **Spring Boot Prod ([application-prod.properties](file:///c:/Users/anike/Projects/Super-30/AutoPay-Manager/src/main/resources/application-prod.properties)):**
  - `server.port=${SERVER_PORT:8080}`, `server.address=${SERVER_BIND_ADDRESS:127.0.0.1}`, native forwarded headers behind HTTPS reverse proxy.
  - `server.servlet.session.cookie.secure=true`, `http-only=true`, `same-site=lax`.
  - `spring.jpa.hibernate.ddl-auto=validate`, error stack traces disabled.
  - Validated at startup by [ProductionSecurityConfig.java](file:///c:/Users/anike/Projects/Super-30/AutoPay-Manager/src/main/java/com/autopaymanager/config/ProductionSecurityConfig.java) (enforces verified MySQL TLS `VERIFY_IDENTITY`/`VERIFY_CA`).
- **Pre-built Static Bundle:** `src/main/resources/static/` + [SpaController.java](file:///c:/Users/anike/Projects/Super-30/AutoPay-Manager/src/main/java/com/autopaymanager/controller/SpaController.java) also forwards SPA routes to `index.html`.

---

## 3. Backend Inspection Summary

### 3.1 Project Structure (`src/main/java/com/autopaymanager/`)

- **Entry point:** `AutopayManagerApplication.java` (`@SpringBootApplication`, `@EnableScheduling`).
- **Config:** `CorsConfig`, `CsrfProtectionInterceptor`, `PasswordEncoderConfig` (`BCryptPasswordEncoder`), `ProductionSecurityConfig`, `WebMvcConfig` (scopes CSRF interceptor to `/api/**`).
- **Controllers:** `AuthController`, `UserController`, `AutopayController`, `TransactionController`, `ReminderController`, `SpaController`.
- **Services:** `RestAuthSessionService`, `RestCsrfService`, `UserService`, `AutopayService`, `PaymentTransactionService`, `ReminderService`, `ReminderScheduler`.
- **Repositories:** `UserRepository`, `AutopayRepository`, `PaymentTransactionRepository`, `ReminderRepository` (using `@EntityGraph` to avoid N+1 and `LazyInitializationException` with `open-in-view=false`).
- **Exceptions:** `GlobalExceptionHandler` (`@RestControllerAdvice(annotations = RestController.class)`) returning uniform `ErrorResponse` JSON.
- **Note:** Full Spring Security filter chain is **not** used—only `spring-security-crypto` (`BCryptPasswordEncoder`) is included. Auth and CSRF are enforced via `RestAuthSessionService` and `CsrfProtectionInterceptor`.

### 3.2 Database Entities & Enums

| Table | Entity | Columns / Constraints | Relationships |
|---|---|---|---|
| `users` | [User.java](file:///c:/Users/anike/Projects/Super-30/AutoPay-Manager/src/main/java/com/autopaymanager/entity/User.java) | `id` (PK), `full_name` (NOT NULL), `email` (NOT NULL, UNIQUE), `password_hash` (NOT NULL), `created_at` (NOT NULL) | One-to-many owner of `autopays` |
| `autopays` | [Autopay.java](file:///c:/Users/anike/Projects/Super-30/AutoPay-Manager/src/main/java/com/autopaymanager/entity/Autopay.java) | `id` (PK), `merchant_name` (NOT NULL), `amount` `DECIMAL(10,2)` (> 0), `billing_cycle` (ENUM), `next_payment_date` (DATE, NOT NULL), `last_payment_date` (DATE, nullable), `payment_method` (NOT NULL), `status` (ENUM), `created_at` (NOT NULL), `user_id` (FK) | `ManyToOne` → `users` |
| `payment_transactions` | [PaymentTransaction.java](file:///c:/Users/anike/Projects/Super-30/AutoPay-Manager/src/main/java/com/autopaymanager/entity/PaymentTransaction.java) | `id` (PK), `amount` `DECIMAL(10,2)` (> 0), `transaction_date` (DATE, NOT NULL), `transaction_status` (ENUM), `transaction_reference` (NOT NULL), `autopay_id` (FK) | `ManyToOne` → `autopays` |
| `reminders` | [Reminder.java](file:///c:/Users/anike/Projects/Super-30/AutoPay-Manager/src/main/java/com/autopaymanager/entity/Reminder.java) | `id` (PK), `reminder_date` (DATE, NOT NULL), `days_before` (INT ≥ 0), `reminder_status` (ENUM), `created_at` (NOT NULL), `autopay_id` (FK) | `ManyToOne` → `autopays` |

**Enums:**
- `AutopayStatus`: `ACTIVE`, `PAUSED`, `CANCELLED`
- `BillingCycle`: `WEEKLY`, `MONTHLY`, `QUARTERLY`, `YEARLY`
- `ReminderStatus`: `PENDING`, `SENT`, `CANCELLED`
- `TransactionStatus`: `SUCCESSFUL`, `FAILED`, `PENDING`

### 3.3 Complete REST API Inventory

All paths are under `/api`. **Auth:** `JSESSIONID` cookie resolved server-side (client-supplied `userId` is never accepted). **CSRF:** `X-CSRF-TOKEN` header required on every `POST`, `PUT`, `PATCH`, `DELETE`.

#### Auth (`/api/auth`) — [AuthController.java](file:///c:/Users/anike/Projects/Super-30/AutoPay-Manager/src/main/java/com/autopaymanager/controller/AuthController.java)

| Method | Endpoint | Auth | CSRF | Request Body | Success Response | Notes |
|---|---|---|---|---|---|---|
| `GET` | `/api/auth/csrf` | Public | No | — | `200` `{ csrfToken, headerName }` | Creates session if missing; returns session-bound token |
| `POST` | `/api/auth/register` | Public | Yes | `{ fullName, email, password }` (`password` max 72 chars) | `201` `{ message, user, csrfToken }` | Normalizes email lowercase; BCrypt hashes; rotates session & CSRF token; `409` on duplicate email |
| `POST` | `/api/auth/login` | Public | Yes | `{ email, password }` | `200` `{ message, user, csrfToken }` | Invalidates old session, creates new session (fixation prevention), rotates CSRF token; `401` on invalid credentials |
| `POST` | `/api/auth/logout` | Session | Yes | — | `200` `{ message }` | Invalidates CSRF token and `HttpSession` (safe if repeated) |

#### User (`/api/users`) — [UserController.java](file:///c:/Users/anike/Projects/Super-30/AutoPay-Manager/src/main/java/com/autopaymanager/controller/UserController.java)

| Method | Endpoint | Auth | CSRF | Request Body | Success Response | Notes |
|---|---|---|---|---|---|---|
| `GET` | `/api/users/me` | Required | No | — | `200` `UserResponse` `{ id, fullName, email, createdAt }` | Excludes `passwordHash` |
| `PUT` | `/api/users/me` | Required | Yes | `{ fullName }` (`@NotBlank`, max 255) | `200` `UserResponse` | **Only `fullName` is editable.** Email and password cannot be changed |

#### Autopays (`/api/autopays`) — [AutopayController.java](file:///c:/Users/anike/Projects/Super-30/AutoPay-Manager/src/main/java/com/autopaymanager/controller/AutopayController.java)

| Method | Endpoint | Auth | CSRF | Request Body | Success Response | Notes |
|---|---|---|---|---|---|---|
| `GET` | `/api/autopays` | Required | No | — | `200` `AutopayResponse[]` | Unpaginated list for owner |
| `GET` | `/api/autopays/summary` | Required | No | — | `200` `AutopaySummaryResponse` | Dashboard metrics: `activeAutopaysCount`, `totalAutopaysCount`, `monthlyRecurringTotal`, `upcomingPaymentsCount`, `pendingRemindersCount`, `upcomingPayments[]`, `recentReminders[]` (up to 5) |
| `GET` | `/api/autopays/{id}` | Required | No | — | `200` `AutopayResponse` | `403` if owned by another user; `404` if missing |
| `POST` | `/api/autopays` | Required | Yes | `{ merchantName, amount, billingCycle, nextPaymentDate, lastPaymentDate?, paymentMethod }` | `201` `AutopayResponse` | Created as `ACTIVE`; auto-generates 7d/1d/0d reminders (skips past dates) |
| `PUT` | `/api/autopays/{id}` | Required | Yes | `{ merchantName, amount, billingCycle, nextPaymentDate, paymentMethod }` | `200` `AutopayResponse` | `409` if `CANCELLED`; regenerates pending reminders if `nextPaymentDate` changes |
| `PATCH` | `/api/autopays/{id}/pause` | Required | Yes | — | `200` `AutopayResponse` | `ACTIVE` → `PAUSED`; cancels pending reminders (`409` otherwise) |
| `PATCH` | `/api/autopays/{id}/resume` | Required | Yes | — | `200` `AutopayResponse` | `PAUSED` → `ACTIVE`; regenerates fresh pending reminders (`409` otherwise) |
| `DELETE` | `/api/autopays/{id}` | Required | Yes | — | `200` `AutopayResponse` | **Soft permanent cancel** (`status=CANCELLED`); preserves DB row & transaction history; cancels pending reminders; cannot be reactivated |

*`AutopayResponse`: `{ id, merchantName, amount, billingCycle, nextPaymentDate, lastPaymentDate, paymentMethod, status, createdAt, userId }`.*
*Amount validation: `@Positive`, `@Digits(integer=8, fraction=2)`.*

#### Transactions (`/api/transactions`) — [TransactionController.java](file:///c:/Users/anike/Projects/Super-30/AutoPay-Manager/src/main/java/com/autopaymanager/controller/TransactionController.java)

| Method | Endpoint | Auth | CSRF | Request Body | Success Response | Notes |
|---|---|---|---|---|---|---|
| `GET` | `/api/transactions` | Required | No | — | `200` `PaymentTransactionResponse[]` | Unpaginated, sorted `transactionDate DESC, id DESC` |
| `GET` | `/api/transactions/autopay/{autopayId}` | Required | No | — | `200` `PaymentTransactionResponse[]` | Ownership checked via autopay; sorted `transactionDate DESC` |
| `GET` | `/api/transactions/{transactionId}` | Required | No | — | `200` `PaymentTransactionResponse` | Ownership checked via parent autopay |
| `POST` | `/api/transactions` | Required | Yes | `{ autopayId, amount, transactionDate?, transactionStatus, transactionReference }` | `201` `PaymentTransactionResponse` | Defaults `transactionDate` to today if omitted. On `SUCCESSFUL`, updates **only** `autopay.lastPaymentDate` — `nextPaymentDate` stays unchanged |

*`PaymentTransactionResponse`: `{ id, autopayId, merchantName, amount, transactionDate, transactionStatus, transactionReference }`.*

#### Reminders (`/api/reminders`) — [ReminderController.java](file:///c:/Users/anike/Projects/Super-30/AutoPay-Manager/src/main/java/com/autopaymanager/controller/ReminderController.java)

| Method | Endpoint | Auth | CSRF | Request Body | Success Response | Notes |
|---|---|---|---|---|---|---|
| `GET` | `/api/reminders` | Required | No | — | `200` `ReminderResponse[]` | Unpaginated, sorted `reminderDate ASC` |
| `GET` | `/api/reminders/autopay/{autopayId}` | Required | No | — | `200` `ReminderResponse[]` | Ownership checked via autopay |
| `PATCH` | `/api/reminders/{id}/sent` | Required | Yes | — | `200` `ReminderResponse` | `PENDING` → `SENT` (`409` if already `SENT` or `CANCELLED`) |
| `PATCH` | `/api/reminders/{id}/cancel` | Required | Yes | — | `200` `ReminderResponse` | `PENDING` → `CANCELLED` (`409` otherwise) |

*`ReminderResponse`: `{ id, autopayId, merchantName, amount, reminderDate, daysBefore, reminderStatus, createdAt }`.*

#### Standard Error Payload (`ErrorResponse`)

```json
{
  "timestamp": "2026-12-23T00:00:00",
  "status": 400,
  "error": "Bad Request",
  "message": "Validation failed for one or more fields",
  "path": "/api/autopays",
  "validationErrors": { "amount": "Amount must be greater than zero" }
}
```

### 3.4 Key Business Rules (Keep in Backend — Do Not Reimplement Divergently)

1. **Monthly equivalent normalization ([AutopayService.java](file:///c:/Users/anike/Projects/Super-30/AutoPay-Manager/src/main/java/com/autopaymanager/service/AutopayService.java#L381-L394)):**
   - `MONTHLY` = `amount`
   - `WEEKLY` = `amount × 52 / 12`
   - `QUARTERLY` = `amount / 3`
   - `YEARLY` = `amount / 12`
   - Sum rounded `HALF_UP` to 2 decimals. Only `ACTIVE` autopays count.
2. **Reminder generation & scheduler ([ReminderService.java](file:///c:/Users/anike/Projects/Super-30/AutoPay-Manager/src/main/java/com/autopaymanager/service/ReminderService.java), [ReminderScheduler.java](file:///c:/Users/anike/Projects/Super-30/AutoPay-Manager/src/main/java/com/autopaymanager/service/ReminderScheduler.java)):**
   - Default reminders created at `nextPaymentDate - 7d`, `- 1d`, and `0d` (past dates skipped, non-cancelled duplicates prevented).
   - Daily cron at **9:00 AM IST (`Asia/Kolkata`)** moves due `PENDING` reminders to `SENT` (if mandate `ACTIVE`) or `CANCELLED` (if `PAUSED`/`CANCELLED`).
3. **Transaction recording rule ([PaymentTransactionService.java](file:///c:/Users/anike/Projects/Super-30/AutoPay-Manager/src/main/java/com/autopaymanager/service/PaymentTransactionService.java#L72-L76)):**
   - Recording a `SUCCESSFUL` transaction updates **only** `autopay.lastPaymentDate`. It intentionally does **not** advance `nextPaymentDate`.
4. **Autopay cancellation is permanent:** `CANCELLED` mandates cannot be edited or resumed; rows and transaction history remain in MySQL.

### 3.5 Authentication, Session & CSRF Flow

```mermaid
sequenceDiagram
    participant App as Flutter App (Dio + CookieJar)
    participant API as Spring Boot API
    participant Sess as Server HttpSession (30m)

    App->>API: GET /api/auth/csrf
    API->>Sess: Create session + generate 32-byte CSRF token
    API-->>App: 200 { csrfToken, headerName: "X-CSRF-TOKEN" } + Set-Cookie: JSESSIONID

    App->>API: GET /api/users/me (Cookie: JSESSIONID)
    API-->>App: 401 (if unauthenticated) OR 200 UserResponse (session restored)

    App->>API: POST /api/auth/login (Cookie: JSESSIONID, X-CSRF-TOKEN)
    API->>Sess: Invalidate old session, create new session, rotate CSRF token
    API-->>App: 200 { message, user, csrfToken (NEW) } + Set-Cookie: JSESSIONID (NEW)
    Note over App: Store rotated csrfToken (memory/secure storage) & updated cookie

    App->>API: POST/PUT/PATCH/DELETE /api/** (Cookie: JSESSIONID, X-CSRF-TOKEN)
    API-->>App: 200/201 (or 401 session expired / 403 invalid CSRF)

    App->>API: POST /api/auth/logout (Cookie: JSESSIONID, X-CSRF-TOKEN)
    API->>Sess: Invalidate CSRF token + HttpSession
    API-->>App: 200 { message }
    Note over App: Clear CookieJar + stored CSRF token
```

*Important nuance:* `RestAuthSessionService` enforces a **30-minute idle timeout (`1800s`)** via `SESSION_LAST_ACTIVITY_MILLIS`, and **there is no refresh-token endpoint**. Because Flutter receives a `JSESSIONID` cookie in `Set-Cookie` (not a JWT), the app must persist cookies (using `dio_cookie_manager` + a persistent `CookieJar` backed by encrypted storage or app-private files) and gracefully handle `401` on relaunch after 30+ minutes of inactivity by returning to Login.

### 3.6 Explicitly Absent Backend Capabilities

Inspected across all Java files in `src/main/java/`:
- ❌ **No JWT / OAuth / refresh tokens** (session cookie + CSRF only)
- ❌ **No Forgot Password / Password Reset** endpoints or email/SMTP service
- ❌ **No Change Password** endpoint
- ❌ **No Email update** or **Account deletion** endpoint
- ❌ **No File upload / download / receipt attachment** endpoints
- ❌ **No Push Notifications (FCM / APNs)** or device-token registration API
- ❌ **No Email / SMS delivery** (ReminderScheduler only updates DB `reminder_status` to `SENT`)
- ❌ **No Pagination / server-side filtering / sorting** query params on list endpoints
- ❌ **No Dedicated Calendar endpoint** (a read-only calendar view can be computed from `GET /api/autopays` + `GET /api/reminders` dates)
- ❌ **No Payment Gateway / real auto-debit execution** (transactions are manually logged)
- ❌ **No Dark Mode preference** stored in backend or implemented in web CSS

---

## 4. Existing React Web Frontend Analysis

### 4.1 Screen & Route Inventory

| Route | Component | Auth | Key Features & API Calls |
|---|---|---|---|
| `/` (logged out) | [HomePage.jsx](file:///c:/Users/anike/Projects/Super-30/AutoPay-Manager/frontend/src/pages/HomePage.jsx) | Public | Marketing landing page, Features, How It Works, Cycle/Alert concepts, CTA to Login/Register |
| `/login` | [LoginPage.jsx](file:///c:/Users/anike/Projects/Super-30/AutoPay-Manager/frontend/src/pages/LoginPage.jsx) | Public | Email/password sign-in, animated recurring journey visual, field validation → `POST /api/auth/login` |
| `/register` | [RegisterPage.jsx](file:///c:/Users/anike/Projects/Super-30/AutoPay-Manager/frontend/src/pages/RegisterPage.jsx) | Public | Full name, email, password, confirm password (max 72 chars) → `POST /api/auth/register` |
| `/` (logged in) | [DashboardPage.jsx](file:///c:/Users/anike/Projects/Super-30/AutoPay-Manager/frontend/src/pages/DashboardPage.jsx) | Protected | Hero Monthly Recurring Load (₹), Upcoming Active Debits, Active Mandates, Pending Reminders, Monthly Burn by Cycle bars, Funding Channel Exposure bars, Upcoming Payments table, Scheduled Alert Queue → `GET /api/autopays/summary`, `GET /api/autopays`, `GET /api/transactions` |
| `/autopays` | [AutopaysPage.jsx](file:///c:/Users/anike/Projects/Super-30/AutoPay-Manager/frontend/src/pages/AutopaysPage.jsx) | Protected | Status tabs (`ALL`, `ACTIVE`, `PAUSED`, `CANCELLED`), search, Pause/Resume, Edit modal, Record Payment shortcut modal, Permanent Cancel confirmation modal, link to Ledger → `/api/autopays*`, `POST /api/transactions` |
| `/autopays/new` | [AddAutopayPage.jsx](file:///c:/Users/anike/Projects/Super-30/AutoPay-Manager/frontend/src/pages/AddAutopayPage.jsx) | Protected | Create mandate form (`WEEKLY`/`MONTHLY`/`QUARTERLY`/`YEARLY`; methods: `UPI`, `Credit Card`, `Debit Card`, `Bank Account`, `Other`), live mandate preview card, auto-generated reminder milestones preview → `POST /api/autopays` |
| `/transactions` | [TransactionsPage.jsx](file:///c:/Users/anike/Projects/Super-30/AutoPay-Manager/frontend/src/pages/TransactionsPage.jsx) | Protected | Summary KPIs (Successful Volume, Pending, Failed), status tabs, filter by mandate (`?autopayId=`), search by ref/merchant, Record Payment modal with auto-generated `TXN-YYYYMMDD-XXXX` ref → `/api/transactions*`, `GET /api/autopays` |
| `/reminders` | [RemindersPage.jsx](file:///c:/Users/anike/Projects/Super-30/AutoPay-Manager/frontend/src/pages/RemindersPage.jsx) | Protected | 9:00 AM IST scheduler rule banner, status tabs (`PENDING`, `SENT`, `CANCELLED`, `ALL`), merchant search, Mark Sent, Cancel → `/api/reminders*` |
| `/profile` | [ProfilePage.jsx](file:///c:/Users/anike/Projects/Super-30/AutoPay-Manager/frontend/src/pages/ProfilePage.jsx) | Protected | Edit `fullName`, read-only `email`, `user.id`, `createdAt` → `GET /api/users/me`, `PUT /api/users/me` |

**Navigation Shell ([AppLayout.jsx](file:///c:/Users/anike/Projects/Super-30/AutoPay-Manager/frontend/src/components/AppLayout.jsx)):**
- Desktop: floating top pill bar with 5 nav items (`Overview`, `My Autopays`, `New Mandate`, `Transactions`, `Reminders`), notification bell popover (top 5 pending reminders), and circular initials avatar popover (`Profile`, `Account Settings` → both link to `/profile`, `Sign Out`).
- Mobile CSS already defines a 5-item bottom nav (`Overview`, `Autopays`, `New`, `Ledger`, `Alerts`).

### 4.2 Existing Design System & Brand Identity

Extracted directly from [app.css](file:///c:/Users/anike/Projects/Super-30/AutoPay-Manager/frontend/src/styles/app.css) and [index.html](file:///c:/Users/anike/Projects/Super-30/AutoPay-Manager/frontend/index.html):

| Token | Value | Usage |
|---|---|---|
| Primary Brand (Royal Purple) | `#33205E` | Headings, primary text, dark hero surfaces |
| Primary Deep | `#241546` | Hero gradients, pressed state |
| Primary Mid | `#4A3185` | Layered royal surfaces |
| Accent (Vibrant Purple) | `#7651C9` | CTAs, active nav pill, progress bars, info badges |
| Accent Hover | `#6440B8` | Hover/pressed accent |
| Accent Soft | `#EDE7FA` | Subtle active pill / chip backgrounds |
| Page Background (Soft Lavender) | `#F2EFFB` | Main scaffold background |
| Lavender Mist | `#DCD2F5` | Subtle borders/auras/muted dark-surface text |
| Surface White | `#FFFFFF` | Cards, inputs, sheets |
| Surface Subtle | `#F7F5FC` | Nested containers, table headers |
| Text Secondary | `#655C75` | Subtitles, hints, labels |
| Border / Strong Border | `#E8E2F2` / `#D4C9E8` | Card & input borders |
| Success | `#21865A` (text `#176643`, bg 11%) | `ACTIVE`, `SENT`, `SUCCESSFUL` |
| Warning | `#D99035` (text `#8F560E`, bg 14%) | `PAUSED` |
| Error | `#DC5555` (text `#A52D2D`, bg 11%) | `CANCELLED`, `FAILED`, destructive actions |
| Info | `#7651C9` (text `#4C2E94`, bg 11%) | `PENDING`, scheduled alerts |

- **Typography:** Display: `Plus Jakarta Sans` (600–800) · Body: `Inter` (400–700) · Mono / Refs: `JetBrains Mono` (500–600) · Tabular numerals for `₹` amounts.
- **Radii:** Cards `20px`, modals/hero `24px`, inputs/buttons `10–14px` or pill (`999px`).
- **Icons:** Lucide outline style (`strokeWidth` ~2.0–2.1).
- **Theme Mode:** Light mode only (no dark mode CSS in web app).
- **Brand Assets (reusable directly in Flutter `assets/brand/`):**
  - `frontend/public/brand/autopay-emblem.png` (165 KB — 3D purple calendar + bell + card emblem, ideal for splash, app icon, compact headers)
  - `frontend/public/brand/autopay-logo-full.png` (436 KB — full horizontal lockup: emblem + "AutoPay Manager — Smart Recurring Payments")
- **Terminology & Formatting:** Amounts formatted as Indian Rupees `₹` with `en_IN` grouping (e.g., `₹1,299.00`); terms used: *Mandate*, *Autopay*, *Billing Cycle*, *Funding Channel*, *Ledger*, *Pre-Debit Alert*.

---

## 5. Feature Inventory Matrix

| Feature | Status | Backend API | Web UI | Mobile Support |
|---|---|---|---|---|
| CSRF token initialization | Working | `GET /api/auth/csrf` | Yes | Ready |
| User registration | Working | `POST /api/auth/register` | Yes | Ready |
| User login | Working | `POST /api/auth/login` | Yes | Ready |
| User logout | Working | `POST /api/auth/logout` | Yes | Ready |
| Session restore (within 30m idle) | Working | `GET /api/users/me` | Yes | Ready (with persistent CookieJar) |
| View & edit profile (`fullName`) | Working | `GET`/`PUT /api/users/me` | Yes | Ready |
| Dashboard KPIs & upcoming summary | Working | `GET /api/autopays/summary` | Yes | Ready |
| Cycle & payment method breakdown | Working (client-computed from API) | `GET /api/autopays` | Yes | Ready |
| Create autopay + auto reminders | Working | `POST /api/autopays` | Yes | Ready |
| List, search & filter autopays | Working | `GET /api/autopays` | Yes | Ready (client-side filter/search) |
| Autopay detail view | Partial (API exists; web uses table/modal) | `GET /api/autopays/{id}` | No dedicated page | Ready (dedicated mobile screen!) |
| Edit autopay (+ reminder resync) | Working | `PUT /api/autopays/{id}` | Yes (modal) | Ready |
| Pause / Resume autopay | Working | `PATCH .../pause`, `.../resume` | Yes | Ready |
| Cancel autopay (permanent soft cancel) | Working | `DELETE /api/autopays/{id}` | Yes (modal) | Ready |
| Payment history & filter by autopay | Working | `GET /api/transactions`, `/autopay/{id}` | Yes | Ready |
| Record manual payment transaction | Working | `POST /api/transactions` | Yes (modal) | Ready |
| Single transaction detail | Backend-only | `GET /api/transactions/{id}` | No | Ready (optional detail sheet) |
| List reminders & filter by status | Working | `GET /api/reminders`, `/autopay/{id}` | Yes | Ready |
| Mark reminder SENT / Cancel reminder | Working | `PATCH .../sent`, `.../cancel` | Yes | Ready |
| Recurring payment calendar | Not implemented | Derived from `nextPaymentDate` & `reminderDate` | No | Read-only calendar built strictly from live autopay/reminder dates |
| Account Settings | Partial (web links to `/profile`) | None beyond `PUT /api/users/me` | Alias to Profile | Limited to profile/app info/logout/local theme or clearly noted |
| Forgot Password / Password Reset | **Not implemented** | **Missing API** | No | **Cannot be functional** — document gap; do not fake |
| Change Password / Email update | **Not implemented** | **Missing API** | No | **Cannot be functional** — document gap |
| File/receipt upload & download | **Not implemented** | **Missing API** | No | **Not supported** — document gap |
| Push notifications (FCM) | **Not implemented** | **Missing API** | No | **Not supported server-side** (can show in-app pending reminders; optional local scheduled notifications documented separately) |
| Pagination on lists | **Not implemented** | **Missing API** | No | Not supported server-side; client handles full list safely |
| Dark mode | Not implemented | N/A | Light only | Optional client-side toggle or light-only to match web |

---

## 6. Issues & Inconsistencies Found in Existing Repo (Do Not Break — Documented)

1. **Dev port mismatch (Web):** [application.properties](file:///c:/Users/anike/Projects/Super-30/AutoPay-Manager/src/main/resources/application.properties#L5) sets `server.port=8090`, while [apiClient.js](file:///c:/Users/anike/Projects/Super-30/AutoPay-Manager/frontend/src/api/apiClient.js#L4) defaults to `http://localhost:8080`. (Docker Compose maps `8080:8090`, so Docker matches `8080`.)
2. **Test DB safety hazard:** [application-test.properties](file:///c:/Users/anike/Projects/Super-30/AutoPay-Manager/src/test/resources/application-test.properties#L6-L14) comments say `autopay_manager_test`, but the actual JDBC URL points to `localhost:3306/autopay_manager` with `ddl-auto=create-drop`. Avoid running `mvn test` against a real DB until fixed.
3. **Comment drift in `application.properties`:** Line 28 comment describes `'validate'`, while line 29 sets `spring.jpa.hibernate.ddl-auto=update`.
4. **Hardcoded dev DB credentials:** `application.properties` has `root`/`root` (whereas `application-prod.properties` safely requires env vars).
5. **No Forgot Password / Password Reset / Push Notification APIs** exist anywhere in the backend.

---

## 7. Mobile UI/UX Redesign Strategy (Mobile-First, Same Brand)

- **Same identity:** Copy `autopay-emblem.png` and `autopay-logo-full.png` into `mobile/assets/brand/`. Use the exact Royal Purple `#33205E` / Vibrant Purple `#7651C9` / Soft Lavender `#F2EFFB` palette, `Plus Jakarta Sans` + `Inter` + `JetBrains Mono`, semantic status badges, INR (`₹`) `en_IN` formatting, and matching terminology.
- **Native mobile layout (no shrunk desktop tables):**
  - **Bottom Navigation Bar** (5 touch-friendly destinations): `Overview`, `Autopays`, `Add` (center accent action or tab), `Ledger`, `Alerts`.
  - **Profile & Calendar:** Accessible from top app bar avatar button (`Profile` / `Settings` / `Logout`) and quick link / calendar icon from Overview & Alerts (keeping bottom nav clean at 5 items).
  - **Cards instead of wide data tables:** Compact mandate cards showing merchant initial avatar, amount + cycle, next due date, payment method chip, status badge, and tap-to-open **Subscription Detail** screen.
  - **Forms & Keyboards:** `SingleChildScrollView` + `keyboardDismissBehavior`, proper `TextInputType` (email, decimal number), `DatePicker` for dates, bottom-sheet/chip selectors for billing cycle & payment method, inline Jakarta validation errors mapped from `ErrorResponse.validationErrors`.
  - **States & Feedback:** Shimmer/loading spinner, illustrated empty states with CTA, inline error banners with Retry, Snackbar/Toast notifications, pull-to-refresh (`RefreshIndicator`), and confirmation dialogs for permanent mandate cancellation and logout.
  - **Accessibility & Sizing:** SafeArea, portrait-first layout, min 48×48dp touch targets, tested across compact (360×640) and tall (412×915) Android viewports.
  - **Theme:** Light theme matching the existing web platform by default (no dark mode exists in the web app; can keep architecture ready for dark theme via `ThemeData`).

---

## 8. Flutter Implementation Plan

### 8.1 Project Location & Architecture

Create a new Flutter project inside **`mobile/`** at the repo root (leaves backend and React untouched):

```text
mobile/
  assets/
    brand/
      autopay-emblem.png
      autopay-logo-full.png
  lib/
    main.dart
    core/
      config/
        api_config.dart          # Centralized URLs (emulator, LAN, prod HTTPS via --dart-define)
      constants/
        app_constants.dart       # Payment methods, cycles, timeouts, storage keys
      theme/
        app_colors.dart          # Exact Royal Purple & Soft Lavender tokens
        app_theme.dart           # Material 3 ThemeData + Typography
      utils/
        formatters.dart          # INR ₹ en_IN, date display, monthly eq, reminder preview, ref gen
      errors/
        api_exception.dart       # Maps ErrorResponse (status, message, validationErrors) + network errors
    models/
      user_model.dart
      subscription_model.dart    # Autopay + AutopaySummary + enums
      payment_model.dart         # PaymentTransaction + TransactionStatus
      notification_model.dart    # Reminder + ReminderStatus
    services/
      api_service.dart           # Dio + CookieJar + Secure CSRF storage + interceptors + timeouts
      auth_service.dart
      subscription_service.dart
      payment_service.dart
      notification_service.dart
    providers/
      auth_provider.dart
      dashboard_provider.dart
      subscription_provider.dart
      payment_provider.dart
      notification_provider.dart
    routes/
      app_routes.dart
    widgets/
      common/                    # BrandLogo, StatusBadge, PaymentMethodBadge, EmptyState, ErrorBanner, ConfirmDialog
      dashboard/                 # HeroMonthlyCard, BreakdownBarCard, UpcomingItemTile
      subscriptions/             # AutopayCard, MandatePreviewCard, RecordPaymentSheet
    screens/
      splash/                    # Session restore + animated emblem
      auth/                      # LoginScreen, RegisterScreen, ForgotPasswordInfoScreen (clearly notes backend gap)
      dashboard/                 # HomeDashboardScreen (Overview + Upcoming + Alert Queue)
      subscriptions/             # AutopaysListScreen, ActiveAutopaysFilter, AutopayDetailScreen, AddEditAutopayScreen
      payments/                  # PaymentHistoryScreen (with autopay filter + Record Payment)
      calendar/                  # RecurringCalendarScreen (computed from live autopays + reminders)
      notifications/             # RemindersScreen (Upcoming / Sent / Cancelled + Mark Sent / Cancel)
      profile/                   # ProfileScreen (view + edit fullName + Sign Out)
      settings/                  # SettingsScreen (app info, API environment display in debug, backend limitations note)
  test/
```

### 8.2 Recommended Packages

- **Networking & Cookies:** `dio`, `cookie_jar`, `dio_cookie_manager`, `path_provider`
- **Secure Storage:** `flutter_secure_storage` (stores CSRF token securely; sensitive session metadata)
- **State Management:** `provider` (clean, lightweight, matches the requested `providers/` layout)
- **UI & Typography:** `google_fonts` (`Plus Jakarta Sans`, `Inter`, `JetBrains Mono`), `lucide_icons_flutter` (or `lucide_icons`), `intl` (INR `en_IN` formatting & dates)
- **Calendar:** `table_calendar` (renders live `nextPaymentDate` & `reminderDate` markers without fake data)
- **Connectivity Feedback:** `connectivity_plus` (optional graceful offline banner)

### 8.3 Centralized API Configuration (`lib/core/config/api_config.dart`)

- Configurable via `--dart-define=API_BASE_URL=...` (never hardcodes `localhost` for production).
- Defaults in debug mode:
  - Android Emulator: `http://10.0.2.2:8080` (matches `docker-compose.yml` mapped host port `8080`).
  - Physical Android device: pass `--dart-define=API_BASE_URL=http://<PC-LAN-IP>:8080`.
  - Release / Production: require HTTPS URL via `--dart-define=API_BASE_URL=https://<api-domain>` (with assertion/guard against `localhost` or `http://` in release builds).
- Android debug manifest config: `network_security_config.xml` (debug only, or scoped to local dev hosts) allowing cleartext HTTP only during development, keeping HTTPS enforced in release.
- Timeouts: `connectTimeout = 15s`, `receiveTimeout = 20s`, `sendTimeout = 15s`.

### 8.4 Screen-to-API Mapping & Gaps

| Flutter Screen | Backend API(s) | Notes |
|---|---|---|
| SplashScreen | `GET /api/auth/csrf`, `GET /api/users/me` | Restores existing session if still valid; routes to Home or Login |
| LoginScreen | `POST /api/auth/login` | Saves rotated `csrfToken` + cookie |
| RegisterScreen | `POST /api/auth/register` | Validates max 72-char password & matching confirmation |
| ForgotPassword / Reset | *None (Missing API)* | **Do not fake.** Either show clear "Contact admin / backend reset not yet available" notice or omit button until backend supports it |
| HomeDashboardScreen | `GET /api/autopays/summary`, `GET /api/autopays`, `GET /api/transactions` | Matches web KPIs, cycle & method breakdown, upcoming list, recent reminders |
| AutopaysListScreen | `GET /api/autopays` | Tabs: All / Active / Paused / Cancelled + search |
| AutopayDetailScreen | `GET /api/autopays/{id}`, `PATCH .../pause`, `PATCH .../resume`, `DELETE /api/autopays/{id}`, `GET /api/transactions/autopay/{id}`, `GET /api/reminders/autopay/{id}` | Dedicated mobile detail screen with edit, record payment, pause/resume, cancel with confirmation |
| AddEditAutopayScreen | `POST /api/autopays`, `PUT /api/autopays/{id}` | Live preview card + 7d/1d/0d reminder milestone preview |
| PaymentHistoryScreen | `GET /api/transactions`, `GET /api/transactions/autopay/{id}`, `POST /api/transactions` | Summary cards + mandate filter + Record Payment bottom sheet |
| RecurringCalendarScreen | `GET /api/autopays`, `GET /api/reminders` | Read-only month calendar showing live debit dates & reminder dates |
| RemindersScreen | `GET /api/reminders`, `PATCH .../sent`, `PATCH .../cancel` | Explains daily 9:00 AM IST scheduler |
| ProfileScreen | `GET /api/users/me`, `PUT /api/users/me`, `POST /api/auth/logout` | Editable `fullName`; read-only `email`, `id`, `createdAt` |
| SettingsScreen | None (read-only info) | App version, notification scheduler info, logout, clearly noted unsupported server features |

### 8.5 Security & Data Consistency Safeguards

- Never store passwords in plain text or logs.
- Never expose MySQL credentials or connect directly to MySQL.
- Persist CSRF token in `flutter_secure_storage`; persist cookies in app-private storage (cleared completely on logout and 401 expiry).
- Strip `Cookie`/`X-CSRF-TOKEN` from any debug logging.
- Single `AuthProvider` expiry handler clears session and redirects cleanly to Login on `401`.
- Guard against duplicate concurrent CSRF refreshes / duplicate form submits (`isSubmitting` flags).
- No local caching of sensitive financial records beyond in-memory provider state for the active session.

### 8.6 Testing & Verification Plan

1. Registration & duplicate-email error handling.
2. Login (valid + invalid credentials) and CSRF rotation.
3. Session persistence across app restart (within 30m idle window).
4. Logout (session invalidated server-side; cookie + CSRF cleared locally).
5. Dashboard live data loading, cycle & funding channel breakdowns, pull-to-refresh.
6. Autopay creation (with reminder generation verified).
7. Autopay editing (including nextPaymentDate change resyncing reminders).
8. Autopay pause, resume, and permanent cancel (with confirmation dialog).
9. Payment history, filtering by autopay, recording `SUCCESSFUL` / `PENDING` / `FAILED` (verifying `lastPaymentDate` updates while `nextPaymentDate` stays unchanged).
10. Reminders list, Mark Sent, Cancel.
11. API validation error display (`ErrorResponse.validationErrors`) & expired session (`401`) handling.
12. Offline / timeout / unreachable backend retry UX.
13. Multiple Android screen sizes (compact + tall portrait).
14. Bidirectional sync: Web → Mobile and Mobile → Web across create/edit/pause/cancel/payment/profile updates.
15. `flutter analyze`, `flutter test` (models, formatters, providers, widget tests), and `flutter build apk --release --dart-define=API_BASE_URL=https://...` verification.

### 8.7 Phased Implementation Order

1. **Scaffold & Core** — Create `mobile/`, copy brand assets, configure `pubspec.yaml`, `api_config.dart`, theme tokens, formatters, exceptions, `api_service.dart` (Dio + CookieJar + CSRF).
2. **Models, Services & Providers** — Build typed DTOs, REST service wrappers, and Provider state classes.
3. **Auth & Navigation Shell** — Splash, Login, Register, Forgot Password info notice, 5-tab bottom navigation shell + avatar menu.
4. **Core Feature Screens** — Dashboard, Autopays list & detail, Add/Edit Autopay, Record Payment, Payment History, Recurring Calendar, Reminders, Profile, Settings.
5. **Android Config & Polish** — App icon/splash branding, debug cleartext config, release build config, loading/empty/error states.
6. **Testing & Documentation** — Unit/widget tests, `flutter analyze`, APK build, live end-to-end verification against Docker backend, plus `MOBILE_APP_IMPLEMENTATION.md`, `MOBILE_API_MAPPING.md`, `MOBILE_TESTING_REPORT.md`, and `MOBILE_SETUP_GUIDE.md`.

### 8.8 Open Decisions Before Starting Implementation

1. **State management:** `Provider` (recommended, lightweight) vs `Riverpod`?
2. **Forgot Password screen:** Omit the button on Login, or include a link to a clear informational screen explaining that backend password-reset email API is not yet implemented?
3. **Dark Mode:** Light-only (exact parity with the web platform) or also add a local Dark Mode toggle?
4. **Existing backend safety fix:** Should we keep `src/` 100% untouched (recommended), or also fix the `application-test.properties` DB URL (`autopay_manager` → `autopay_manager_test`) separately?
