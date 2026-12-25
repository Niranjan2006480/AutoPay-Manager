# AutoPay-Manager — Complete Project Audit

**Audit Date:** 2026-12-25  
**Repository:** `AutoPay-Manager`  
**Stack:** Java 17 · Spring Boot 3.3.5 · Spring Data JPA · MySQL 8.0 · React 18 + Vite · Nginx · Docker Compose

---

## 1. Existing Architecture Summary

| Layer | Technology & Key Files | Notes |
|---|---|---|
| Backend Core | `src/main/java/com/autopaymanager/AutopayManagerApplication.java` | `@EnableScheduling` active |
| Security & Session | `RestAuthSessionService`, `RestCsrfService`, `CsrfProtectionInterceptor`, `PasswordEncoderConfig`, `CorsConfig`, `ProductionSecurityConfig` | Uses `spring-security-crypto` (`BCryptPasswordEncoder`) + hardened `HttpSession` + session-bound `X-CSRF-TOKEN` (no full Spring Security filter chain) |
| Entities | `User`, `Autopay`, `PaymentTransaction`, `Reminder` + enums (`AutopayStatus`, `BillingCycle`, `TransactionStatus`, `ReminderStatus`) | Clean JPA entities with LAZY `@ManyToOne` + `@EntityGraph` |
| Repositories | `UserRepository`, `AutopayRepository`, `PaymentTransactionRepository`, `ReminderRepository` | Uses `@EntityGraph` to avoid `LazyInitializationException` with `open-in-view=false` |
| Services | `UserService`, `AutopayService`, `PaymentTransactionService`, `ReminderService`, `ReminderScheduler` | Clean separation; DTO mapping inside service layer |
| Controllers | `AuthController`, `UserController`, `AutopayController`, `ReminderController`, `TransactionController`, `SpaController` | REST APIs under `/api/**`; mobile API mapping documented in `MOBILE_API_MAPPING.md` |
| Frontend | React 18 + Vite + React Router v6 + Lucide icons (`frontend/src/`) | Royal Purple & Soft Lavender design system in `app.css` |
| Deployment | `Dockerfile`, `docker-compose.yml`, `frontend/Dockerfile`, `frontend/nginx.conf` | Named persistent volume `autopay-manager_mysql_data` |
| Mobile Client | `mobile/` (Flutter) | Maps 1:1 to existing `/api/**` routes |

---

## 2. Critical Bugs & Risks Discovered

| # | Severity | File | Issue | Resolution |
|---|---|---|---|---|
| 1 | **CRITICAL** | `src/test/resources/application-test.properties` | Points `spring.datasource.url` to `autopay_manager` with `ddl-auto=create-drop` — running tests would DESTROY the live database! | Change immediately to `autopay_manager_test` using env vars `${TEST_DB_HOST:localhost}:${TEST_DB_PORT:3306}` and `spring.flyway.enabled=false`. |
| 2 | **HIGH** | `src/main/resources/application.properties` | `spring.jpa.hibernate.ddl-auto=update` contradicts `Stage4ProductionConfigTest` (expects `validate`) and risks unintended schema drift. Hardcoded `root`/`root` credentials instead of `${DB_USERNAME:root}` / `${DB_PASSWORD:root}`. | Restore `ddl-auto=validate`, add Flyway migrations with `baseline-on-migrate=true`, and use environment variable placeholders. |
| 3 | **HIGH** | `src/main/java/com/autopaymanager/entity/Reminder.java` | No database unique constraint preventing duplicate reminders across scheduler restarts or concurrent requests. | Add unique key constraint / idempotent checks and `notification` inbox table with unique `dedupe_key`. |
| 4 | **MEDIUM** | `src/main/java/com/autopaymanager/controller/SpaController.java` | Only lists initial 9 SPA paths; new routes (`/autopays/{id}`, `/calendar`, `/trials`, `/analytics`, `/insights`, `/settings`) need forwarding. | Add new SPA paths to `SpaController`. |
| 5 | **MEDIUM** | `src/main/java/com/autopaymanager/service/AutopayService.java` | No centralized `BillingCalculationService`; missing `HALF_YEARLY` / `CUSTOM` cycles, month-end/leap-year safe advancement, and skipped-cycle catch-up. | Introduce `BillingCalculationService` and delegate all date/spend math to it. |
| 6 | **MEDIUM** | `src/main/java/com/autopaymanager/entity/PaymentTransaction.java` | Missing `REFUNDED` status, `paymentMethod`, `description`, `currency`, `manualEntry`, `updatedAt`, and edit endpoint. | Add backward-compatible fields and `PUT /api/transactions/{id}` + CSV export. |
| 7 | **MEDIUM** | `frontend/` | `node_modules` not installed locally; `vitest` cannot run until `npm ci` runs. | Document/install dependencies if network allows or verify inside Docker build. |

---

## 3. Feature-by-Feature Audit Classification

| Feature | Status | Details |
|---|---|---|
| User Registration & Login | **Fully implemented** | BCrypt hashing, email normalization, session fixation protection, CSRF rotation, 30m idle timeout |
| User Profile Update (`fullName`) | **Fully implemented** | `GET /api/users/me`, `PUT /api/users/me` |
| Change Password | **Not implemented** | No endpoint or UI form |
| User Preferences / Settings | **Not implemented** | Hardcoded reminder offsets `{7, 1, 0}`, currency `INR`, timezone `Asia/Kolkata` |
| Subscription CRUD | **Partially implemented** | Basic create/read/update/pause/resume/cancel work; missing `description`, `category`, `currency`, `startDate`, `notes`, `updatedAt`, `HALF_YEARLY`, `CUSTOM`, backend search/filter/sort/pagination, and details page |
| Billing Date Calculation Engine | **Partially implemented** | Only basic monthly equivalent conversion exists inside `AutopayService`; missing centralized service, next-date advancement with month-end/leap-year handling, skipped cycles, and yearly projection |
| Automated Reminder Scheduler | **Partially implemented** | Daily 9:00 AM IST cron exists and transitions due `PENDING` -> `SENT`/`CANCELLED`; missing DB unique constraint, snooze/dismiss, overdue surfacing, configurable intervals, and read/unread in-app notifications |
| Transaction Management | **Partially implemented** | Create & list exist; missing `REFUNDED` status, `currency`, `paymentMethod`, `description`, `manualEntry` flag, edit transaction, date-range/merchant filtering, monthly summary, and CSV export |
| Dashboard & Analytics | **Partially implemented** | Basic summary KPIs + cycle/method bars exist; missing active/paused/cancelled breakdown, overdue count, yearly projection, spending trend chart, category chart, status chart, monthly-vs-yearly chart, and dedicated Analytics page |
| Free Trial Management | **Not implemented** | No entity, repository, service, controller, or UI page |
| Subscription Price History | **Not implemented** | No price-change audit entity, automatic tracking on amount update, percentage/annual impact calculation, or timeline UI |
| Payment Calendar | **Not implemented** | No web calendar page or calendar API endpoint |
| Smart Subscription Insights | **Not implemented** | No rule-based insight engine, endpoint, or UI page |
| Docker & Nginx Deployment | **Fully implemented** (needs validation) | Multi-stage builds, health check, persistent volume `autopay-manager_mysql_data`, reverse proxy `/api/` configured; needs `ddl-auto=validate` alignment once Flyway is added |
