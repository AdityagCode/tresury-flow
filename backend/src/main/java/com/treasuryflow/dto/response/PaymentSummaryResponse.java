package com.treasuryflow.dto.response;

import com.treasuryflow.enums.PaymentStatus;

import java.math.BigDecimal;
import java.time.Instant;

/** A payment as shown in lists. */
public record PaymentSummaryResponse(
        Long id,
        String referenceNo,
        String vendorName,
        String sourceAccountName,
        BigDecimal amount,
        String currency,
        PaymentStatus status,
        String createdByName,
        Instant createdAt) {
}
