-- =====================================================================
-- Email notification module: transactional outbox, templates, settings,
-- password reset and OTP verification. Every email table carries school_id.
-- =====================================================================

-- Per-school mail settings. SMTP credentials are NOT stored here: they come from environment variables.
CREATE TABLE email_settings (
    id                     BIGINT AUTO_INCREMENT PRIMARY KEY,
    school_id              BIGINT       NOT NULL,
    provider               VARCHAR(20)  NOT NULL,
    from_email             VARCHAR(150),
    from_name              VARCHAR(150),
    reply_to               VARCHAR(150),
    enabled                BOOLEAN      NOT NULL DEFAULT TRUE,
    fee_reminders_enabled  BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at             DATETIME(6)  NOT NULL,
    updated_at             DATETIME(6),
    version                BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT uk_email_settings_school UNIQUE (school_id),
    CONSTRAINT fk_email_settings_school FOREIGN KEY (school_id) REFERENCES schools (id) ON DELETE CASCADE
);

-- Customised templates. Built-in defaults live in code; a row here overrides one template for one school.
CREATE TABLE email_templates (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    school_id     BIGINT       NOT NULL,
    template_key  VARCHAR(40)  NOT NULL,
    subject       VARCHAR(200) NOT NULL,
    html_body     MEDIUMTEXT   NOT NULL,
    enabled       BOOLEAN      NOT NULL DEFAULT TRUE,
    updated_by    BIGINT,
    created_at    DATETIME(6)  NOT NULL,
    updated_at    DATETIME(6),
    version       BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT uk_email_template UNIQUE (school_id, template_key),
    CONSTRAINT fk_email_template_school FOREIGN KEY (school_id) REFERENCES schools (id) ON DELETE CASCADE,
    CONSTRAINT fk_email_template_user FOREIGN KEY (updated_by) REFERENCES users (id) ON DELETE SET NULL
);

-- Transactional outbox: rows are written in the same transaction as the business change and sent later.
CREATE TABLE email_notifications (
    id                   BIGINT AUTO_INCREMENT PRIMARY KEY,
    school_id            BIGINT        NOT NULL,
    event_id             VARCHAR(150)  NOT NULL,
    template_key         VARCHAR(40)   NOT NULL,
    recipient_email      VARCHAR(150)  NOT NULL,
    recipient_name       VARCHAR(150),
    subject              VARCHAR(250)  NOT NULL,
    html_body            MEDIUMTEXT,
    text_body            MEDIUMTEXT    NOT NULL,
    status               VARCHAR(20)   NOT NULL,
    attempts             INT           NOT NULL DEFAULT 0,
    max_attempts         INT           NOT NULL DEFAULT 4,
    next_attempt_at      DATETIME(6)   NOT NULL,
    locked_by            VARCHAR(100),
    locked_until         DATETIME(6),
    last_error           VARCHAR(1000),
    sent_at              DATETIME(6),
    provider_message_id  VARCHAR(250),
    related_entity       VARCHAR(60),
    related_id           BIGINT,
    created_by           BIGINT,
    created_at           DATETIME(6)   NOT NULL,
    updated_at           DATETIME(6),
    version              BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT uk_email_event UNIQUE (school_id, event_id),
    CONSTRAINT fk_email_notification_school FOREIGN KEY (school_id) REFERENCES schools (id) ON DELETE CASCADE,
    CONSTRAINT fk_email_notification_user FOREIGN KEY (created_by) REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT chk_email_attempts CHECK (attempts >= 0 AND attempts <= max_attempts)
);
CREATE INDEX idx_email_due ON email_notifications (status, next_attempt_at);
CREATE INDEX idx_email_school_status ON email_notifications (school_id, status, created_at);

-- Attachments: either stored bytes, or a reference (e.g. FEE_RECEIPT:42) rendered to PDF when the email is sent.
CREATE TABLE email_attachments (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    notification_id  BIGINT        NOT NULL,
    file_name        VARCHAR(200)  NOT NULL,
    content_type     VARCHAR(100)  NOT NULL,
    source_type      VARCHAR(30),
    source_ref       VARCHAR(100),
    content          LONGBLOB,
    created_at       DATETIME(6)   NOT NULL,
    updated_at       DATETIME(6),
    version          BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT fk_email_attachment_notification FOREIGN KEY (notification_id) REFERENCES email_notifications (id) ON DELETE CASCADE
);
CREATE INDEX idx_email_attachment_notification ON email_attachments (notification_id);

-- Password reset: only a SHA-256 hash of the emailed token is stored; single use, short expiry.
CREATE TABLE password_reset_tokens (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id       BIGINT       NOT NULL,
    token_hash    VARCHAR(64)  NOT NULL,
    expires_at    DATETIME(6)  NOT NULL,
    used_at       DATETIME(6),
    requested_ip  VARCHAR(45),
    created_at    DATETIME(6)  NOT NULL,
    updated_at    DATETIME(6),
    version       BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT uk_password_reset_token UNIQUE (token_hash),
    CONSTRAINT fk_password_reset_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

-- One-time passwords (e.g. email verification): salted hash, expiry and attempt counter.
CREATE TABLE otp_codes (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id      BIGINT       NOT NULL,
    purpose      VARCHAR(30)  NOT NULL,
    code_hash    VARCHAR(64)  NOT NULL,
    salt         VARCHAR(32)  NOT NULL,
    expires_at   DATETIME(6)  NOT NULL,
    attempts     INT          NOT NULL DEFAULT 0,
    consumed_at  DATETIME(6),
    created_at   DATETIME(6)  NOT NULL,
    updated_at   DATETIME(6),
    version      BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT fk_otp_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);
CREATE INDEX idx_otp_user_purpose ON otp_codes (user_id, purpose, consumed_at);

ALTER TABLE users ADD COLUMN email_verified BOOLEAN NOT NULL DEFAULT FALSE;
