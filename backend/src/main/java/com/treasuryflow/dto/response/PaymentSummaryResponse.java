package com.treasuryflow.dto.response;

import com.treasuryflow.enums.PaymentStatus;

import java.math.BigDecimal;
import java.time.Instant;

/** A payment as shown in lists. {@code flagged} is true when any risk check failed. */
public record PaymentSummaryResponse(
        Long id,
        String referenceNo,
        String vendorName,
        String sourceAccountName,
        BigDecimal amount,
        String currency,
        PaymentStatus status,
        boolean flagged,
        String createdByName,
        Instant createdAt) {
}
