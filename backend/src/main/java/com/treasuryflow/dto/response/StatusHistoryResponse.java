package com.treasuryflow.dto.response;

import com.treasuryflow.enums.PaymentStatus;

import java.time.Instant;

/** One step of a payment's timeline. {@code changedBy} is null when the system made the change. */
public record StatusHistoryResponse(
        PaymentStatus fromStatus,
        PaymentStatus toStatus,
        NamedRef changedBy,
        String remarks,
        Instant changedAt) {
}
