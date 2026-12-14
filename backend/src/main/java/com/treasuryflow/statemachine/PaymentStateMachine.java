package com.treasuryflow.statemachine;

import com.treasuryflow.entity.PaymentRequest;
import com.treasuryflow.entity.PaymentStatusHistory;
import com.treasuryflow.entity.User;
import com.treasuryflow.enums.PaymentStatus;
import com.treasuryflow.exception.InvalidStatusTransitionException;
import com.treasuryflow.repository.PaymentStatusHistoryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * The single entry point for changing a payment's status. Every change is checked
 * against the lifecycle in {@link PaymentStatus} and written to the status history.
 *
 * <p>Both methods must run inside the caller's transaction, so the status change and
 * its history row are committed together or not at all.
 */
@Component
@RequiredArgsConstructor
public class PaymentStateMachine {

    private static final String CREATED_REMARKS = "Payment request created";

    private final PaymentStatusHistoryRepository historyRepository;

    /** Writes the first history row for a payment that has just been saved. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void recordCreation(PaymentRequest payment, User createdBy) {
        historyRepository.save(
                PaymentStatusHistory.record(payment, null, payment.getStatus(), createdBy, CREATED_REMARKS));
    }

    /**
     * Moves the payment to {@code target} and records who did it.
     *
     * @param actor   the user making the change, or {@code null} when the system makes it
     * @param remarks why the change was made, shown in the payment's timeline
     * @throws InvalidStatusTransitionException if the lifecycle does not allow the move;
     *                                          nothing is changed or recorded in that case
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void transition(PaymentRequest payment, PaymentStatus target, User actor, String remarks) {
        PaymentStatus previous = payment.transitionTo(target);
        historyRepository.save(PaymentStatusHistory.record(payment, previous, target, actor, remarks));
    }
}
