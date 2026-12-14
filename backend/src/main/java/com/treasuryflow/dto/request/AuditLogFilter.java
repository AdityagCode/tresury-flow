package com.treasuryflow.dto.request;

import com.treasuryflow.enums.AuditAction;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

/** Optional filters for the audit log, bound from query parameters. Dates are inclusive business dates. */
public record AuditLogFilter(
        Long userId,
        AuditAction action,
        String entityType,
        Long entityId,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
}
