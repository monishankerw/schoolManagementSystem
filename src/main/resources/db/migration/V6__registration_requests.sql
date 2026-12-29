-- People ask for an account on the public Register page; the administrator approves or rejects.
CREATE TABLE registration_requests (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    person_type    VARCHAR(20)  NOT NULL,
    first_name     VARCHAR(60)  NOT NULL,
    last_name      VARCHAR(60),
    phone          VARCHAR(20)  NOT NULL,
    email          VARCHAR(120),
    admission_no   VARCHAR(30),
    date_of_birth  DATE,
    gender         VARCHAR(10),
    designation    VARCHAR(80),
    username       VARCHAR(60)  NOT NULL,
    password_hash  VARCHAR(100),
    status         VARCHAR(20)  NOT NULL,
    decided_by     VARCHAR(60),
    decided_at     DATETIME(6),
    created_at     DATETIME(6)  NOT NULL,
    updated_at     DATETIME(6),
    version        BIGINT       NOT NULL DEFAULT 0
);
CREATE INDEX idx_registration_request_status ON registration_requests (status, id);
