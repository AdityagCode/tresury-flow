-- TreasuryFlow initial schema (MySQL 8.0.16+; CHECK constraints are enforced from that version)
-- Money columns use DECIMAL(15,2). Timestamps are stored in UTC.

CREATE TABLE users (
    id              BIGINT        NOT NULL AUTO_INCREMENT,
    full_name       VARCHAR(100)  NOT NULL,
    email           VARCHAR(150)  NOT NULL,
    password_hash   VARCHAR(100)  NOT NULL,
    role            VARCHAR(20)   NOT NULL,
    approval_limit  DECIMAL(15,2) NULL,
    active          BOOLEAN       NOT NULL DEFAULT TRUE,
    failed_login_attempts INT     NOT NULL DEFAULT 0,
    locked_until    DATETIME(6)   NULL,
    created_at      DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at      DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_users_email UNIQUE (email),
    CONSTRAINT chk_users_role CHECK (role IN ('ADMIN', 'EMPLOYEE', 'FINANCE_MANAGER', 'APPROVER')),
    CONSTRAINT chk_users_approval_limit CHECK (
        (role = 'APPROVER' AND approval_limit IS NOT NULL AND approval_limit > 0)
        OR (role <> 'APPROVER' AND approval_limit IS NULL)
    )
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE refresh_tokens (
    id          BIGINT      NOT NULL AUTO_INCREMENT,
    user_id     BIGINT      NOT NULL,
    token_hash  CHAR(64)    NOT NULL,
    expires_at  DATETIME(6) NOT NULL,
    revoked     BOOLEAN     NOT NULL DEFAULT FALSE,
    created_at  DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_refresh_tokens_hash UNIQUE (token_hash),
    CONSTRAINT fk_refresh_tokens_user FOREIGN KEY (user_id) REFERENCES users (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE bank_accounts (
    id               BIGINT        NOT NULL AUTO_INCREMENT,
    account_name     VARCHAR(100)  NOT NULL,
    bank_name        VARCHAR(100)  NOT NULL,
    account_number   VARCHAR(30)   NOT NULL,
    currency         CHAR(3)       NOT NULL DEFAULT 'INR',
    balance          DECIMAL(15,2) NOT NULL,
    reserved_amount  DECIMAL(15,2) NOT NULL DEFAULT 0.00,
    daily_limit      DECIMAL(15,2) NOT NULL,
    active           BOOLEAN       NOT NULL DEFAULT TRUE,
    version          BIGINT        NOT NULL DEFAULT 0,
    created_at       DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at       DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_bank_accounts_number UNIQUE (account_number),
    CONSTRAINT chk_bank_accounts_balance CHECK (balance >= 0),
    CONSTRAINT chk_bank_accounts_reserved CHECK (reserved_amount >= 0 AND reserved_amount <= balance),
    CONSTRAINT chk_bank_accounts_daily_limit CHECK (daily_limit > 0)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE vendors (
    id              BIGINT       NOT NULL AUTO_INCREMENT,
    name            VARCHAR(150) NOT NULL,
    account_number  VARCHAR(30)  NOT NULL,
    ifsc_code       CHAR(11)     NOT NULL,
    blocklisted     BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_vendors_bank_account UNIQUE (account_number, ifsc_code)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE payment_requests (
    id                 BIGINT        NOT NULL AUTO_INCREMENT,
    reference_no       VARCHAR(30)   NOT NULL,
    vendor_id          BIGINT        NOT NULL,
    source_account_id  BIGINT        NOT NULL,
    amount             DECIMAL(15,2) NOT NULL,
    purpose            VARCHAR(255)  NOT NULL,
    status             VARCHAR(20)   NOT NULL,
    created_by         BIGINT        NOT NULL,
    reviewed_by        BIGINT        NULL,
    approved_by        BIGINT        NULL,
    rejection_reason   VARCHAR(255)  NULL,
    idempotency_key    VARCHAR(64)   NOT NULL,
    created_at         DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at         DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    version            BIGINT        NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT uk_payment_reference UNIQUE (reference_no),
    CONSTRAINT uk_payment_idempotency UNIQUE (created_by, idempotency_key),
    CONSTRAINT fk_payment_vendor   FOREIGN KEY (vendor_id)         REFERENCES vendors (id),
    CONSTRAINT fk_payment_account  FOREIGN KEY (source_account_id) REFERENCES bank_accounts (id),
    CONSTRAINT fk_payment_creator  FOREIGN KEY (created_by)        REFERENCES users (id),
    CONSTRAINT fk_payment_reviewer FOREIGN KEY (reviewed_by)       REFERENCES users (id),
    CONSTRAINT fk_payment_approver FOREIGN KEY (approved_by)       REFERENCES users (id),
    CONSTRAINT chk_payment_amount CHECK (amount > 0),
    CONSTRAINT chk_payment_status CHECK (status IN (
        'PENDING_REVIEW', 'PENDING_APPROVAL', 'APPROVED', 'PROCESSING',
        'COMPLETED', 'FAILED', 'REJECTED', 'CANCELLED'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE INDEX idx_payment_status       ON payment_requests (status);
CREATE INDEX idx_payment_creator      ON payment_requests (created_by, created_at);
-- Duplicate check: same vendor and amount within a time window
CREATE INDEX idx_payment_vendor_amount ON payment_requests (vendor_id, amount, created_at);
-- Daily limit check: spend per account per day
CREATE INDEX idx_payment_account_date ON payment_requests (source_account_id, created_at);

CREATE TABLE payment_status_history (
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    payment_id   BIGINT       NOT NULL,
    from_status  VARCHAR(20)  NULL,
    to_status    VARCHAR(20)  NOT NULL,
    changed_by   BIGINT       NULL COMMENT 'NULL means the system made the change',
    remarks      VARCHAR(255) NULL,
    changed_at   DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT fk_history_payment FOREIGN KEY (payment_id) REFERENCES payment_requests (id),
    CONSTRAINT fk_history_user    FOREIGN KEY (changed_by) REFERENCES users (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE INDEX idx_history_payment ON payment_status_history (payment_id, changed_at);

CREATE TABLE risk_rules (
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    code         VARCHAR(40)  NOT NULL,
    description  VARCHAR(255) NULL,
    params       JSON         NULL,
    action       VARCHAR(10)  NOT NULL,
    enabled      BOOLEAN      NOT NULL DEFAULT TRUE,
    updated_at   DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_risk_rules_code UNIQUE (code),
    CONSTRAINT chk_risk_rules_action CHECK (action IN ('BLOCK', 'FLAG'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE risk_check_results (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    payment_id  BIGINT       NOT NULL,
    rule_code   VARCHAR(40)  NOT NULL,
    action      VARCHAR(10)  NOT NULL,
    passed      BOOLEAN      NOT NULL,
    message     VARCHAR(255) NULL,
    checked_at  DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT fk_risk_result_payment FOREIGN KEY (payment_id) REFERENCES payment_requests (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE INDEX idx_risk_result_payment ON risk_check_results (payment_id);

CREATE TABLE transactions (
    id             BIGINT        NOT NULL AUTO_INCREMENT,
    payment_id     BIGINT        NOT NULL,
    account_id     BIGINT        NOT NULL,
    amount         DECIMAL(15,2) NOT NULL,
    balance_after  DECIMAL(15,2) NULL,
    status         VARCHAR(15)   NOT NULL,
    bank_ref       VARCHAR(40)   NULL,
    failure_reason VARCHAR(255)  NULL,
    processed_at   DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT fk_transaction_payment FOREIGN KEY (payment_id) REFERENCES payment_requests (id),
    CONSTRAINT fk_transaction_account FOREIGN KEY (account_id) REFERENCES bank_accounts (id),
    CONSTRAINT chk_transaction_status CHECK (status IN ('SUCCESS', 'FAILED'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE INDEX idx_transaction_payment ON transactions (payment_id);
CREATE INDEX idx_transaction_account ON transactions (account_id, processed_at);

CREATE TABLE audit_logs (
    id           BIGINT      NOT NULL AUTO_INCREMENT,
    user_id      BIGINT      NULL,
    action       VARCHAR(50) NOT NULL,
    entity_type  VARCHAR(40) NULL,
    entity_id    BIGINT      NULL,
    details      JSON        NULL,
    ip_address   VARCHAR(45) NULL,
    created_at   DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT fk_audit_user FOREIGN KEY (user_id) REFERENCES users (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE INDEX idx_audit_user_date   ON audit_logs (user_id, created_at);
CREATE INDEX idx_audit_action_date ON audit_logs (action, created_at);
CREATE INDEX idx_audit_entity      ON audit_logs (entity_type, entity_id);
