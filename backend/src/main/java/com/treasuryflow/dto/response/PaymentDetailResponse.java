package com.treasuryflow.dto.response;

import com.treasuryflow.enums.PaymentStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** A payment with everyone involved and its full status timeline. */
public record PaymentDetailResponse(
        Long id,
        String referenceNo,
        PaymentStatus status,
        BigDecimal amount,
        String currency,
        String purpose,
        NamedRef vendor,
        NamedRef sourceAccount,
        NamedRef createdBy,
        NamedRef reviewedBy,
        NamedRef approvedBy,
        String rejectionReason,
        Instant createdAt,
        Instant updatedAt,
        List<StatusHistoryResponse> history) {
}
