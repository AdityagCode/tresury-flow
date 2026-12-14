package com.treasuryflow.dto.response;

import com.treasuryflow.enums.TransactionStatus;

import java.math.BigDecimal;
import java.time.Instant;

/** A bank transaction as Admin and Finance Manager see it, including the balance afterwards. */
public record TransactionResponse(
        Long id,
        Long paymentId,
        String paymentReferenceNo,
        String vendorName,
        NamedRef account,
        BigDecimal amount,
        String currency,
        TransactionStatus status,
        BigDecimal balanceAfter,
        String bankRef,
        String failureReason,
        Instant processedAt) {
}
