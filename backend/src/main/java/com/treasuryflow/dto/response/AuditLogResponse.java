package com.treasuryflow.dto.response;

import java.time.Instant;
import java.util.Map;

/** One audit entry. {@code user} is null for system actions and unknown login emails. */
public record AuditLogResponse(
        Long id,
        String action,
        NamedRef user,
        String entityType,
        Long entityId,
        Map<String, Object> details,
        String ipAddress,
        Instant createdAt) {
}
