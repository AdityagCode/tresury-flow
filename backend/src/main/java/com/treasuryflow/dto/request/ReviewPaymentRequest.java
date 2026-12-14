package com.treasuryflow.dto.request;

import com.treasuryflow.enums.ReviewDecision;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Remarks are optional when forwarding and required when rejecting (checked in the service). */
public record ReviewPaymentRequest(
        @NotNull ReviewDecision decision,
        @Size(max = 255) String remarks) {
}
