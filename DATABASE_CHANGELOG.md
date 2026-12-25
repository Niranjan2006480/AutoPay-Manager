# AutoPay-Manager — Database Changelog

**Database Engine:** MySQL 8.0 (`autopay_manager`)  
**Docker Persistent Volume:** `autopay-manager_mysql_data` (MUST be preserved — never run `docker compose down -v`)  
**Migration Strategy:** Flyway with `spring.flyway.baseline-on-migrate=true` and `spring.flyway.baseline-version=1` so existing databases keep all tables and rows intact. Hibernate uses `ddl-auto=validate` in `default` and `prod` profiles. Test profile uses isolated `autopay_manager_test` with `ddl-auto=create-drop` and `spring.flyway.enabled=false`.

---

## Baseline (V1 — Pre-existing Tables)

| Table | Purpose |
|---|---|
| `users` | Account identity & BCrypt `password_hash` |
| `autopays` | Recurring payment mandates owned by `users` |
| `payment_transactions` | Recorded debit transactions linked to `autopays` |
| `reminders` | Pre-debit scheduled reminders linked to `autopays` |

## Implemented Migration: `V2__add_production_features.sql` (Additive & Backward-Compatible)

File: `src/main/resources/db/migration/V2__add_production_features.sql`

All new columns are nullable or carry safe defaults so existing rows remain completely valid and untouched.

- **`users`:** Add `updated_at`.
- **`autopays`:** Add `description`, `category` (default `'Other'`), `currency` (default `'INR'`), `start_date`, `custom_interval_days`, `notes`, `updated_at`. Add indexes on `(user_id, status)`, `(user_id, next_payment_date)`, `(user_id, category)`.
- **`payment_transactions`:** Add `currency` (default `'INR'`), `payment_method`, `description`, `manual_entry` (default `TRUE`), `created_at`, `updated_at`. Add indexes on `(autopay_id, transaction_date)`, `(transaction_status)`.
- **`reminders`:** Add `is_read` (default `FALSE`), `read_at`, `snoozed_until`, `dismissed_at`, `reminder_type` (default `'SUBSCRIPTION'`), `title`, `message`, `dedupe_key` (unique). Add indexes on `(reminder_status, reminder_date)`, `(autopay_id, is_read)`.
- **New Table `user_preferences`:** Stores per-user reminder intervals, default currency, timezone, high-spend threshold, notifications toggle, email/in-app flags.
- **New Table `subscription_price_history`:** Audit trail of real amount changes (`autopay_id`, `user_id`, `previous_amount`, `new_amount`, `currency`, `effective_date`, `change_source`, `changed_at`).
- **New Table `free_trials`:** Tracks free trials (`user_id`, `merchant_name`, `description`, `category`, `trial_start_date`, `trial_expiry_date`, `duration_days`, `first_paid_amount`, `currency`, `billing_cycle`, `payment_method`, `status`, `notes`, `converted_autopay_id`, `created_at`, `updated_at`).
- **New Table `in_app_notifications`:** Persistent notification center (`user_id`, `autopay_id`, `reminder_id`, `trial_id`, `notification_type`, `title`, `message`, `due_date`, `amount`, `currency`, `is_read`, `read_at`, `is_dismissed`, `dedupe_key` unique, `created_at`).

## Implemented Migration: `V3__add_google_and_gmail_integrations.sql` (Additive & Backward-Compatible)

File: `src/main/resources/db/migration/V3__add_google_and_gmail_integrations.sql`

- **`users`:** Add `password_login_enabled` (default `TRUE`, set `FALSE` for Google-only accounts while keeping `password_hash NOT NULL`).
- **New Table `user_auth_providers`:** Linked external identities with unique `(provider, provider_subject)` and `(user_id, provider)`.
- **New Table `gmail_connections`:** Independent Gmail OAuth connection per user with AES-256-GCM encrypted access/refresh tokens, `history_cursor`, `sync_days_back`, status, and timestamps.
- **New Table `gmail_sync_history`:** Sync audit history (`sync_type`, `status`, counts, error message, timestamps).
- **New Table `gmail_processed_messages`:** Deduplication table with unique `(gmail_connection_id, gmail_message_id)`.
- **New Table `subscription_detections`:** Review inbox kept separate from `autopays` with unique `dedupe_key`.
- **New Table `subscription_evidence`:** Minimal extracted evidence snippet, matched rule, and source metadata linked to each detection.
