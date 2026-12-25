-- ============================================================================
-- V2__add_production_features.sql
-- Backward-compatible, additive migration for AutoPay-Manager (MySQL 8.0)
-- Preserves all existing tables, columns, foreign keys, and records.
-- ============================================================================

-- 1. Extend existing users table
ALTER TABLE users
    ADD COLUMN updated_at DATETIME(6) NULL;

-- 2. Extend existing autopays table
ALTER TABLE autopays
    ADD COLUMN description VARCHAR(500) NULL,
    ADD COLUMN category VARCHAR(64) NOT NULL DEFAULT 'Other',
    ADD COLUMN currency VARCHAR(10) NOT NULL DEFAULT 'INR',
    ADD COLUMN start_date DATE NULL,
    ADD COLUMN custom_interval_days INT NULL,
    ADD COLUMN notes VARCHAR(1000) NULL,
    ADD COLUMN updated_at DATETIME(6) NULL;

CREATE INDEX idx_autopays_user_status ON autopays (user_id, status);
CREATE INDEX idx_autopays_user_next_date ON autopays (user_id, next_payment_date);
CREATE INDEX idx_autopays_user_category ON autopays (user_id, category);

-- 3. Extend existing payment_transactions table
ALTER TABLE payment_transactions
    ADD COLUMN currency VARCHAR(10) NOT NULL DEFAULT 'INR',
    ADD COLUMN payment_method VARCHAR(100) NULL,
    ADD COLUMN description VARCHAR(500) NULL,
    ADD COLUMN manual_entry BIT(1) NOT NULL DEFAULT b'1',
    ADD COLUMN created_at DATETIME(6) NULL,
    ADD COLUMN updated_at DATETIME(6) NULL;

CREATE INDEX idx_tx_autopay_date ON payment_transactions (autopay_id, transaction_date);
CREATE INDEX idx_tx_status ON payment_transactions (transaction_status);

-- 4. Extend existing reminders table
ALTER TABLE reminders
    ADD COLUMN is_read BIT(1) NOT NULL DEFAULT b'0',
    ADD COLUMN read_at DATETIME(6) NULL,
    ADD COLUMN snoozed_until DATE NULL,
    ADD COLUMN dismissed_at DATETIME(6) NULL,
    ADD COLUMN reminder_type VARCHAR(32) NOT NULL DEFAULT 'SUBSCRIPTION',
    ADD COLUMN title VARCHAR(200) NULL,
    ADD COLUMN message VARCHAR(500) NULL,
    ADD COLUMN dedupe_key VARCHAR(160) NULL;

CREATE UNIQUE INDEX uk_reminders_dedupe_key ON reminders (dedupe_key);
CREATE INDEX idx_reminders_status_date ON reminders (reminder_status, reminder_date);
CREATE INDEX idx_reminders_autopay_read ON reminders (autopay_id, is_read);

-- 5. User preferences table
CREATE TABLE IF NOT EXISTS user_preferences (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    reminder_days_csv VARCHAR(64) NOT NULL DEFAULT '7,1,0',
    default_currency VARCHAR(10) NOT NULL DEFAULT 'INR',
    timezone_id VARCHAR(64) NOT NULL DEFAULT 'Asia/Kolkata',
    high_spend_threshold DECIMAL(12, 2) NOT NULL DEFAULT 10000.00,
    in_app_notifications_enabled BIT(1) NOT NULL DEFAULT b'1',
    overdue_alerts_enabled BIT(1) NOT NULL DEFAULT b'1',
    trial_reminders_enabled BIT(1) NOT NULL DEFAULT b'1',
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_preferences_user (user_id),
    CONSTRAINT fk_user_preferences_user FOREIGN KEY (user_id) REFERENCES users (id)
);

-- 6. Subscription price history table
CREATE TABLE IF NOT EXISTS subscription_price_history (
    id BIGINT NOT NULL AUTO_INCREMENT,
    autopay_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    previous_amount DECIMAL(10, 2) NOT NULL,
    new_amount DECIMAL(10, 2) NOT NULL,
    currency VARCHAR(10) NOT NULL DEFAULT 'INR',
    effective_date DATE NOT NULL,
    change_source VARCHAR(64) NOT NULL DEFAULT 'MANUAL_UPDATE',
    changed_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    KEY idx_price_history_autopay (autopay_id, changed_at),
    KEY idx_price_history_user (user_id, changed_at),
    CONSTRAINT fk_price_history_autopay FOREIGN KEY (autopay_id) REFERENCES autopays (id),
    CONSTRAINT fk_price_history_user FOREIGN KEY (user_id) REFERENCES users (id)
);

-- 7. Free trials table
CREATE TABLE IF NOT EXISTS free_trials (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    merchant_name VARCHAR(255) NOT NULL,
    description VARCHAR(500) NULL,
    category VARCHAR(64) NOT NULL DEFAULT 'Other',
    trial_start_date DATE NOT NULL,
    trial_expiry_date DATE NOT NULL,
    duration_days INT NULL,
    first_paid_amount DECIMAL(10, 2) NOT NULL,
    currency VARCHAR(10) NOT NULL DEFAULT 'INR',
    billing_cycle VARCHAR(32) NOT NULL,
    custom_interval_days INT NULL,
    payment_method VARCHAR(255) NOT NULL,
    status VARCHAR(32) NOT NULL,
    notes VARCHAR(1000) NULL,
    converted_autopay_id BIGINT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NULL,
    PRIMARY KEY (id),
    KEY idx_free_trials_user_status (user_id, status),
    KEY idx_free_trials_expiry (trial_expiry_date, status),
    CONSTRAINT fk_free_trials_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_free_trials_converted_autopay FOREIGN KEY (converted_autopay_id) REFERENCES autopays (id)
);

-- 8. In-app notifications table
CREATE TABLE IF NOT EXISTS in_app_notifications (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    autopay_id BIGINT NULL,
    reminder_id BIGINT NULL,
    trial_id BIGINT NULL,
    notification_type VARCHAR(40) NOT NULL,
    title VARCHAR(200) NOT NULL,
    message VARCHAR(600) NOT NULL,
    due_date DATE NULL,
    amount DECIMAL(10, 2) NULL,
    currency VARCHAR(10) NULL,
    is_read BIT(1) NOT NULL DEFAULT b'0',
    read_at DATETIME(6) NULL,
    is_dismissed BIT(1) NOT NULL DEFAULT b'0',
    dedupe_key VARCHAR(180) NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_notifications_dedupe_key (dedupe_key),
    KEY idx_notifications_user_read (user_id, is_dismissed, is_read, created_at),
    CONSTRAINT fk_notifications_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_notifications_autopay FOREIGN KEY (autopay_id) REFERENCES autopays (id),
    CONSTRAINT fk_notifications_reminder FOREIGN KEY (reminder_id) REFERENCES reminders (id),
    CONSTRAINT fk_notifications_trial FOREIGN KEY (trial_id) REFERENCES free_trials (id)
);
