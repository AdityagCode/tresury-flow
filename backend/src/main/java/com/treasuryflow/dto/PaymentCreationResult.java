package com.treasuryflow.dto;

import com.treasuryflow.dto.response.PaymentDetailResponse;

/**
 * The outcome of a create call. {@code created} is false when the same Idempotency-Key was
 * used before and the existing payment is returned instead of a new one.
 */
public record PaymentCreationResult(PaymentDetailResponse payment, boolean created) {
}
