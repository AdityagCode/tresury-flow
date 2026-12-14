package com.treasuryflow.dto;

import com.treasuryflow.enums.AuditAction;

import java.util.Map;

/**
 * One event to record in the audit log.
 *
 * @param userId     who did it; null for system actions or an unknown login email
 * @param entityType the kind of record affected, for example "USER" or "PAYMENT"
 * @param details    extra facts worth keeping; never passwords or tokens
 * @param ipAddress  the caller's address; when null, the audit service takes it from the current request
 */
public record AuditEvent(
        AuditAction action,
        Long userId,
        String entityType,
        Long entityId,
        Map<String, Object> details,
        String ipAddress) {

    private static final String USER_ENTITY = "USER";
    private static final String PAYMENT_ENTITY = "PAYMENT";

    public static AuditEvent forUser(AuditAction action, Long userId, String ipAddress) {
        return new AuditEvent(action, userId, USER_ENTITY, userId, null, ipAddress);
    }

    public static AuditEvent forUser(AuditAction action, Long userId, String ipAddress,
                                     Map<String, Object> details) {
        return new AuditEvent(action, userId, USER_ENTITY, userId, details, ipAddress);
    }

    public static AuditEvent forPayment(AuditAction action, Long userId, Long paymentId,
                                        Map<String, Object> details) {
        return new AuditEvent(action, userId, PAYMENT_ENTITY, paymentId, details, null);
    }
}
