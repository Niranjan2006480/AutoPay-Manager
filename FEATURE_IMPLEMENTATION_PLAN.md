# AutoPay-Manager — Feature Implementation Plan

All changes are strictly backward-compatible with existing database tables, Docker volume `autopay-manager_mysql_data`, existing REST API contracts (`MOBILE_API_MAPPING.md`), and existing security tests (`Stage4*` & `Stage5*`).

---

## Phase 1: Foundation, Safety Fixes, Auth & Subscription Core
1. Fix `src/test/resources/application-test.properties` to isolate tests to `autopay_manager_test` (with `spring.flyway.enabled=false`).
2. Add Flyway (`flyway-core`, `flyway-mysql`) with `V2__add_production_features.sql` (backward-compatible additive migration; `baseline-on-migrate=true`, `baseline-version=1`).
3. Fix `src/main/resources/application.properties` (`ddl-auto=validate`, env var defaults for DB credentials).
4. Add `ChangePasswordRequest` + `POST /api/users/change-password` (verifies current password with BCrypt, hashes new password, validates strength).
5. Create `UserPreference` entity, repo, service, and controller (`GET/PUT /api/preferences`).
6. Enhance `BillingCycle` (`HALF_YEARLY`, `CUSTOM`) and `Autopay` entity with additive fields (`description`, `category`, `currency`, `startDate`, `customIntervalDays`, `notes`, `updatedAt`).
7. Implement centralized `BillingCalculationService` handling:
   - Next billing date calculation (month-end clamping e.g. Jan 31 -> Feb 28/29, leap years, `WEEKLY`, `MONTHLY`, `QUARTERLY`, `HALF_YEARLY`, `YEARLY`, `CUSTOM`).
   - Skipped cycle catch-up.
   - Monthly equivalent & yearly projected expenditure.
   - Overdue detection.
   - Respecting `PAUSED` / `CANCELLED` states (never advancing billing date due to reminders).
8. Add search, filter (category, status), sort (amount, nextPaymentDate, merchantName), and pagination support to `GET /api/autopays/search` (keeping `GET /api/autopays` intact for mobile/existing tests).
9. Add `SubscriptionPriceHistory` entity, repo, service, and automatic recording inside `AutopayService.updateAutopay` whenever `amount` changes (`GET /api/autopays/{id}/price-history` and `GET /api/price-history`).

## Phase 2: Reminders, Notifications, Transactions & Analytics
1. Enhance `Reminder` entity (`snoozedUntil`, `dismissedAt`, `isRead`, `readAt`, `notificationTitle`, `notificationMessage`, `reminderType`, `dedupeKey` unique index) and `ReminderStatus` (`DISMISSED`, `SNOOZED`).
2. Create `InAppNotification` entity/repo/service/controller (`GET /api/notifications`, unread count, mark read, mark all read, dismiss) — generated idempotently alongside reminders with unique `dedupe_key`.
3. Enhance `ReminderService` & `ReminderScheduler`:
   - Respect user-configured reminder offsets from `UserPreference` (defaulting to `[7, 1, 0]` to preserve existing contract while allowing users to add `3` days or custom offsets; default preference UI highlights 7d, 3d, 1d, 0d).
   - Snooze (`PATCH /api/reminders/{id}/snooze`), Dismiss (`PATCH /api/reminders/{id}/dismiss`), Mark Read (`PATCH /api/reminders/{id}/read`), Mark All Read.
   - Overdue payment alerts and trial expiry alerts.
   - Safe idempotency across restarts using `dedupe_key`.
4. Enhance `PaymentTransaction` entity (`currency`, `paymentMethod`, `description`, `manualEntry`, `updatedAt`) and `TransactionStatus` (`REFUNDED`).
5. Enhance `TransactionController`:
   - `PUT /api/transactions/{id}` (edit permitted fields).
   - `GET /api/transactions/search` (filter by status, autopay, merchant, startDate, endDate + pagination).
   - `GET /api/transactions/summary` (monthly transaction summary).
   - `GET /api/transactions/export` (safe RFC 4180 CSV export with formula-injection protection).
6. Implement `AnalyticsService` & `AnalyticsController` (`GET /api/analytics/dashboard`, `/spending-trend`, `/categories`, `/status-distribution`, `/monthly-vs-yearly`, `/calendar`) using real database records strictly scoped to the logged-in user.

## Phase 3: Free Trial Management & Smart Insights
1. Create `FreeTrial` entity (`TrialStatus`: `ACTIVE`, `EXPIRED`, `CONVERTED`, `CANCELLED`), repo, service, and `FreeTrialController`:
   - Full CRUD (`GET/POST /api/trials`, `GET/PUT/DELETE /api/trials/{id}`).
   - Automatic expiry calculation.
   - Expiry reminders + in-app notifications via scheduler.
   - Convert trial to paid `Autopay` (`POST /api/trials/{id}/convert`).
   - Mark expired / cancel (honest messaging: never claims automatic merchant cancellation).
2. Create `InsightsService` & `InsightsController` (`GET /api/insights`) — strictly rule-based on actual DB data:
   - High recurring expenditure vs user threshold.
   - Possible duplicate subscriptions (same normalized merchant / similar amount & cycle).
   - Active subscriptions with no recent transaction records.
   - Upcoming annual renewals (within 45 days).
   - Recent price increases with estimated annual impact.
   - High category-wise spending share.
   - Expiring free trials.

## Phase 4: React Frontend Upgrade & Full API Integration
1. Add clean reusable chart components (lightweight responsive SVG charts — zero bloated deps needed, matching the Royal Purple palette!) + `ConfirmDialog` + `EmptyState` + `ErrorBanner` + `Pagination`.
2. Update `apiClient.js` with all new API methods while preserving existing ones.
3. Update `AppLayout.jsx` navigation with clean desktop & mobile navigation covering all 12 views.
4. Implement/upgrade pages:
   - `DashboardPage.jsx` (all KPIs + overdue + upcoming + reminders + recent transactions + 4 real charts)
   - `AutopaysPage.jsx` (search, category/status filters, sort, pause/resume/edit/cancel/view details)
   - `AddAutopayPage.jsx` (supports create AND edit with all new fields + live preview)
   - `SubscriptionDetailsPage.jsx` (full details, billing projections, price history timeline, reminders, transactions, quick actions)
   - `CalendarPage.jsx` (monthly payment calendar grid with subscriptions, trials & reminders)
   - `RemindersPage.jsx` (tabs for Upcoming, Due Today, Overdue, Snoozed, Sent, Dismissed/Cancelled + Notifications inbox + read/unread + snooze/dismiss + link to preferences)
   - `TransactionsPage.jsx` (add/edit manual tx with explicit manual badge, date-range/merchant/status filters, monthly summary, CSV export)
   - `FreeTrialsPage.jsx` (create/edit/cancel/mark expired/convert to paid subscription)
   - `AnalyticsPage.jsx` (4 full charts + category table + cycle breakdown + yearly forecast)
   - `InsightsPage.jsx` (rule-based actionable insight cards with evidence)
   - `ProfilePage.jsx` (profile update + change password form)
   - `SettingsPage.jsx` (reminder offsets, default currency, timezone, high-spend threshold)
5. Update `SpaController.java` with all new client routes.

## Phase 5: Verification, Tests & Documentation
1. Write comprehensive JUnit 5 backend tests:
   - `BillingCalculationServiceTest` (unit tests: month-end, leap year, all frequencies, skipped cycles, monthly/yearly projections).
   - `PriceHistoryAndTrialsIntegrationTest`
   - `InsightsAndAnalyticsIntegrationTest`
   - `EnhancedRemindersAndTransactionsIntegrationTest`
   - `AccountPasswordAndPreferencesIntegrationTest`
2. Add frontend Vitest tests for new pages/flows.
3. Verify builds and tests (Java/Maven/Docker/npm as available in environment) and fix any errors.
4. Update all 4 audit/status documents with exact final state.
