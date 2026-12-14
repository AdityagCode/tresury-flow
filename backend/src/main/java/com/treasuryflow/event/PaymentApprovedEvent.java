package com.treasuryflow.event;

/** Published when a payment is approved; processing starts once the approval has committed. */
public record PaymentApprovedEvent(Long paymentId) {
}
