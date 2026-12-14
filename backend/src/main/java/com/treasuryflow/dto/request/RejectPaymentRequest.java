package com.treasuryflow.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RejectPaymentRequest(@NotBlank @Size(max = 255) String reason) {
}
