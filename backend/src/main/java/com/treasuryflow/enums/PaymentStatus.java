package com.treasuryflow.enums;

import java.util.EnumSet;
import java.util.Set;

/**
 * Lifecycle of a payment request. The allowed transitions are defined here, in one place:
 *
 * <pre>
 * PENDING_REVIEW ──► PENDING_APPROVAL ──► APPROVED ──► PROCESSING ──► COMPLETED
 *       │                   │                                   └───► FAILED
 *       ├──► REJECTED       └──► REJECTED
 *       └──► CANCELLED
 * </pre>
 */
public enum PaymentStatus {

    PENDING_REVIEW,
    PENDING_APPROVAL,
    APPROVED,
    PROCESSING,
    COMPLETED,
    FAILED,
    REJECTED,
    CANCELLED;

    public Set<PaymentStatus> allowedNextStatuses() {
        return switch (this) {
            case PENDING_REVIEW -> EnumSet.of(PENDING_APPROVAL, REJECTED, CANCELLED);
            case PENDING_APPROVAL -> EnumSet.of(APPROVED, REJECTED);
            case APPROVED -> EnumSet.of(PROCESSING);
            case PROCESSING -> EnumSet.of(COMPLETED, FAILED);
            case COMPLETED, FAILED, REJECTED, CANCELLED -> EnumSet.noneOf(PaymentStatus.class);
        };
    }

    public boolean canTransitionTo(PaymentStatus target) {
        return target != null && allowedNextStatuses().contains(target);
    }

    public boolean isTerminal() {
        return allowedNextStatuses().isEmpty();
    }
}
