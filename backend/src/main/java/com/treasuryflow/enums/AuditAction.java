package com.treasuryflow.enums;

/** Every kind of event written to the audit log. Payment events are added with the payment flow. */
public enum AuditAction {
    LOGIN_SUCCESS,
    LOGIN_FAILED,
    LOGIN_BLOCKED_LOCKED,
    ACCOUNT_LOCKED,
    LOGOUT,
    REFRESH_TOKEN_REUSED
}
