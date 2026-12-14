package com.treasuryflow.enums;

/** Every kind of event written to the audit log. */
public enum AuditAction {
    LOGIN_SUCCESS,
    LOGIN_FAILED,
    LOGIN_BLOCKED_LOCKED,
    ACCOUNT_LOCKED,
    LOGOUT,
    REFRESH_TOKEN_REUSED,

    PAYMENT_CREATED,
    PAYMENT_BLOCKED,
    PAYMENT_CANCELLED,
    PAYMENT_FORWARDED,
    PAYMENT_REJECTED,
    PAYMENT_APPROVED,
    PAYMENT_COMPLETED,
    PAYMENT_FAILED,

    RISK_RULE_UPDATED
}
