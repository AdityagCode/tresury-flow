package com.treasuryflow.event;

import com.treasuryflow.config.AsyncConfig;
import com.treasuryflow.service.PaymentProcessingService;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Starts processing on a background thread, but only once the approval has committed:
 * the approver gets an answer straight away, and a rolled-back approval never reaches the bank.
 */
@Component
@RequiredArgsConstructor
public class PaymentProcessingListener {

    private final PaymentProcessingService processingService;

    @Async(AsyncConfig.PAYMENT_EXECUTOR)
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onPaymentApproved(PaymentApprovedEvent event) {
        processingService.process(event.paymentId());
    }
}
