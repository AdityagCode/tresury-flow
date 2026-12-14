package com.treasuryflow.dto.request;

import jakarta.validation.constraints.Size;

public record ApprovePaymentRequest(@Size(max = 255) String remarks) {

    public static ApprovePaymentRequest empty() {
        return new ApprovePaymentRequest(null);
    }
}
