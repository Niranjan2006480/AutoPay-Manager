-- ============================================================================
-- V3__add_google_and_gmail_integrations.sql
-- Backward-compatible additive migration for Google Sign-In & Gmail OAuth
-- subscription discovery. Preserves all existing tables, columns, and records.
-- ============================================================================

-- 1. Flag whether a user account has a user-chosen password (false for Google-only accounts)
ALTER TABLE users
    ADD COLUMN password_login_enabled BIT(1) NOT NULL DEFAULT b'1';

-- 2. Linked external authentication provider identities (e.g., GOOGLE)
CREATE TABLE IF NOT EXISTS user_auth_providers (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    provider VARCHAR(32) NOT NULL,
    provider_subject VARCHAR(191) NOT NULL,
    provider_email VARCHAR(255) NULL,
    email_verified BIT(1) NOT NULL DEFAULT b'0',
    linked_at DATETIME(6) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_auth_provider_subject (provider, provider_subject),
    UNIQUE KEY uk_auth_user_provider (user_id, provider),
    KEY idx_auth_providers_user (user_id),
    CONSTRAINT fk_auth_providers_user FOREIGN KEY (user_id) REFERENCES users (id)
);

-- 3. Independent Gmail OAuth connections (tokens encrypted with AES-256-GCM)
CREATE TABLE IF NOT EXISTS gmail_connections (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    google_email VARCHAR(255) NULL,
    google_subject VARCHAR(191) NULL,
    encrypted_access_token TEXT NULL,
    encrypted_refresh_token TEXT NULL,
    token_expiry_at DATETIME(6) NULL,
    granted_scopes VARCHAR(500) NULL,
    connection_status VARCHAR(32) NOT NULL DEFAULT 'CONNECTED',
    history_cursor VARCHAR(128) NULL,
    sync_days_back INT NOT NULL DEFAULT 90,
    last_sync_at DATETIME(6) NULL,
    last_successful_sync_at DATETIME(6) NULL,
    last_sync_error VARCHAR(500) NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gmail_connections_user (user_id),
    KEY idx_gmail_connections_status (connection_status),
    CONSTRAINT fk_gmail_connections_user FOREIGN KEY (user_id) REFERENCES users (id)
);

-- 4. Gmail synchronization audit history
CREATE TABLE IF NOT EXISTS gmail_sync_history (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    gmail_connection_id BIGINT NOT NULL,
    sync_type VARCHAR(32) NOT NULL,
    status VARCHAR(32) NOT NULL,
    messages_scanned INT NOT NULL DEFAULT 0,
    messages_processed INT NOT NULL DEFAULT 0,
    detections_created INT NOT NULL DEFAULT 0,
    duplicates_skipped INT NOT NULL DEFAULT 0,
    error_message VARCHAR(500) NULL,
    started_at DATETIME(6) NOT NULL,
    finished_at DATETIME(6) NULL,
    PRIMARY KEY (id),
    KEY idx_gmail_sync_history_user (user_id, started_at),
    KEY idx_gmail_sync_history_conn (gmail_connection_id, started_at),
    CONSTRAINT fk_gmail_sync_history_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_gmail_sync_history_conn FOREIGN KEY (gmail_connection_id) REFERENCES gmail_connections (id)
);

-- 5. Processed Gmail message tracking (prevents duplicate downloads/processing)
CREATE TABLE IF NOT EXISTS gmail_processed_messages (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    gmail_connection_id BIGINT NOT NULL,
    gmail_message_id VARCHAR(191) NOT NULL,
    thread_id VARCHAR(191) NULL,
    internal_date_ms BIGINT NULL,
    processing_status VARCHAR(32) NOT NULL,
    processed_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gmail_processed_msg (gmail_connection_id, gmail_message_id),
    KEY idx_gmail_processed_user (user_id, processed_at),
    CONSTRAINT fk_gmail_processed_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_gmail_processed_conn FOREIGN KEY (gmail_connection_id) REFERENCES gmail_connections (id)
);

-- 6. Subscription detections review inbox (separate from confirmed autopays)
CREATE TABLE IF NOT EXISTS subscription_detections (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    gmail_connection_id BIGINT NULL,
    merchant_name VARCHAR(255) NOT NULL,
    detected_amount DECIMAL(10, 2) NULL,
    currency VARCHAR(10) NULL,
    email_subject VARCHAR(500) NULL,
    sender VARCHAR(255) NULL,
    received_date DATE NULL,
    payment_date DATE NULL,
    billing_cycle VARCHAR(32) NULL,
    custom_interval_days INT NULL,
    next_payment_date DATE NULL,
    trial_expiry_date DATE NULL,
    previous_amount DECIMAL(10, 2) NULL,
    payment_indicator VARCHAR(32) NULL,
    detection_type VARCHAR(40) NOT NULL,
    confidence_score DECIMAL(4, 2) NOT NULL,
    extraction_status VARCHAR(32) NOT NULL,
    review_status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    confirmed_autopay_id BIGINT NULL,
    source_message_id VARCHAR(191) NULL,
    dedupe_key VARCHAR(191) NULL,
    detected_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_sub_detections_dedupe (dedupe_key),
    KEY idx_sub_detections_user_status (user_id, review_status, detected_at),
    KEY idx_sub_detections_user_merchant (user_id, merchant_name),
    CONSTRAINT fk_sub_detections_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_sub_detections_conn FOREIGN KEY (gmail_connection_id) REFERENCES gmail_connections (id),
    CONSTRAINT fk_sub_detections_autopay FOREIGN KEY (confirmed_autopay_id) REFERENCES autopays (id)
);

-- 7. Supporting evidence records for each subscription detection
CREATE TABLE IF NOT EXISTS subscription_evidence (
    id BIGINT NOT NULL AUTO_INCREMENT,
    detection_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    evidence_type VARCHAR(40) NOT NULL,
    source_message_id VARCHAR(191) NULL,
    source_sender VARCHAR(255) NULL,
    source_subject VARCHAR(500) NULL,
    source_date DATE NULL,
    extracted_snippet VARCHAR(800) NULL,
    matched_rule VARCHAR(128) NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    KEY idx_sub_evidence_detection (detection_id),
    KEY idx_sub_evidence_user (user_id),
    CONSTRAINT fk_sub_evidence_detection FOREIGN KEY (detection_id) REFERENCES subscription_detections (id),
    CONSTRAINT fk_sub_evidence_user FOREIGN KEY (user_id) REFERENCES users (id)
);
