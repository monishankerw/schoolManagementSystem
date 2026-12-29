-- Subscription: free trial of N logins per school, then a paid plan activated with a signed license key.
CREATE TABLE subscriptions (
    id                 BIGINT AUTO_INCREMENT PRIMARY KEY,
    school_id          BIGINT       NOT NULL,
    plan               VARCHAR(20)  NOT NULL,
    trial_login_limit  INT          NOT NULL DEFAULT 10,
    logins_used        INT          NOT NULL DEFAULT 0,
    total_logins       BIGINT       NOT NULL DEFAULT 0,
    expires_at         DATETIME(6),
    activated_at       DATETIME(6),
    created_at         DATETIME(6)  NOT NULL,
    updated_at         DATETIME(6),
    version            BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT uk_subscription_school UNIQUE (school_id),
    CONSTRAINT fk_subscription_school FOREIGN KEY (school_id) REFERENCES schools (id) ON DELETE CASCADE,
    CONSTRAINT chk_subscription_logins CHECK (logins_used >= 0 AND logins_used <= trial_login_limit)
);

-- Every activated license key (a key can be used only once).
CREATE TABLE subscription_licenses (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    school_id     BIGINT       NOT NULL,
    license_id    VARCHAR(36)  NOT NULL,
    plan          VARCHAR(20)  NOT NULL,
    expires_at    DATETIME(6)  NOT NULL,
    activated_by  BIGINT,
    created_at    DATETIME(6)  NOT NULL,
    updated_at    DATETIME(6),
    version       BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT uk_subscription_license UNIQUE (license_id),
    CONSTRAINT fk_subscription_license_school FOREIGN KEY (school_id) REFERENCES schools (id) ON DELETE CASCADE,
    CONSTRAINT fk_subscription_license_user FOREIGN KEY (activated_by) REFERENCES users (id) ON DELETE SET NULL
);

-- Existing schools start a fresh 10-login trial.
INSERT INTO subscriptions (school_id, plan, trial_login_limit, logins_used, total_logins, created_at, version)
SELECT id, 'TRIAL', 10, 0, 0, CURRENT_TIMESTAMP, 0 FROM schools;
