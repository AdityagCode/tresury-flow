package com.treasuryflow.service.impl;

import com.treasuryflow.bank.BankGateway;
import com.treasuryflow.bank.BankTransferRequest;
import com.treasuryflow.bank.BankTransferResult;
import com.treasuryflow.dto.AuditEvent;
import com.treasuryflow.entity.BankAccount;
import com.treasuryflow.entity.PaymentRequest;
import com.treasuryflow.entity.PaymentTransaction;
import com.treasuryflow.enums.AuditAction;
import com.treasuryflow.enums.PaymentStatus;
import com.treasuryflow.repository.PaymentRequestRepository;
import com.treasuryflow.repository.PaymentTransactionRepository;
import com.treasuryflow.service.AuditService;
import com.treasuryflow.service.PaymentProcessingService;
import com.treasuryflow.statemachine.PaymentStateMachine;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;

/**
 * Runs a payment through the bank in three steps, each committed on its own:
 * mark it PROCESSING, call the bank (outside any transaction, since it is slow), then settle.
 * If the app stops between steps, the payment stays APPROVED or PROCESSING and the recovery
 * job calls {@link #process} again.
 */
@Slf4j
@Service
public class PaymentProcessingServiceImpl implements PaymentProcessingService {

    static final int MAX_SETTLE_ATTEMPTS = 3;

    private final PaymentRequestRepository paymentRepository;
    private final PaymentTransactionRepository transactionRepository;
    private final PaymentStateMachine stateMachine;
    private final BankGateway bankGateway;
    private final AuditService auditService;
    private final TransactionTemplate transactionTemplate;

    public PaymentProcessingServiceImpl(PaymentRequestRepository paymentRepository,
                                        PaymentTransactionRepository transactionRepository,
                                        PaymentStateMachine stateMachine,
                                        BankGateway bankGateway,
                                        AuditService auditService,
                                        PlatformTransactionManager transactionManager) {
        this.paymentRepository = paymentRepository;
        this.transactionRepository = transactionRepository;
        this.stateMachine = stateMachine;
        this.bankGateway = bankGateway;
        this.auditService = auditService;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    @Override
    public void process(Long paymentId) {
        Optional<BankTransferRequest> request = startProcessing(paymentId);
        if (request.isEmpty()) {
            return;
        }
        BankTransferResult result;
        try {
            result = bankGateway.transfer(request.get());
        } catch (RuntimeException ex) {
            log.warn("No answer from the bank for payment {}; the recovery job will retry it", paymentId, ex);
            return;
        }
        settle(paymentId, result);
    }

    /** Moves the payment to PROCESSING and returns what to send, or empty if there is nothing to do. */
    private Optional<BankTransferRequest> startProcessing(Long paymentId) {
        try {
            return transactionTemplate.execute(status -> {
                Optional<PaymentRequest> found = paymentRepository.findById(paymentId);
                if (found.isEmpty()) {
                    log.warn("Payment {} to process does not exist", paymentId);
                    return Optional.empty();
                }
                PaymentRequest payment = found.get();
                if (payment.getStatus() == PaymentStatus.APPROVED) {
                    stateMachine.transition(payment, PaymentStatus.PROCESSING, null, "Sent to the bank");
                } else if (payment.getStatus() != PaymentStatus.PROCESSING) {
                    return Optional.empty();
                }
                return Optional.of(toBankRequest(payment));
            });
        } catch (OptimisticLockingFailureException ex) {
            log.info("Payment {} was picked up by another worker", paymentId);
            return Optional.empty();
        }
    }

    /** Retries when another payment changed the same account at the same moment. */
    private void settle(Long paymentId, BankTransferResult result) {
        for (int attempt = 1; attempt <= MAX_SETTLE_ATTEMPTS; attempt++) {
            try {
                transactionTemplate.executeWithoutResult(status -> settleOnce(paymentId, result));
                return;
            } catch (OptimisticLockingFailureException ex) {
                log.info("Concurrent update while settling payment {} (attempt {} of {})",
                        paymentId, attempt, MAX_SETTLE_ATTEMPTS);
            }
        }
        log.warn("Could not settle payment {}; the recovery job will retry it", paymentId);
    }

    private void settleOnce(Long paymentId, BankTransferResult result) {
        PaymentRequest payment = paymentRepository.findById(paymentId).orElseThrow();
        if (payment.getStatus() != PaymentStatus.PROCESSING) {
            return; // already settled by another worker
        }
        BankAccount account = payment.getSourceAccount();
        BigDecimal amount = payment.getAmount();
        if (result.accepted()) {
            BigDecimal balanceAfter = account.debitReserved(amount);
            transactionRepository.save(PaymentTransaction.success(payment, account, amount, balanceAfter, result.bankRef()));
            stateMachine.transition(payment, PaymentStatus.COMPLETED, null, "Paid by the bank, ref " + result.bankRef());
            audit(AuditAction.PAYMENT_COMPLETED, payment, Map.of("bankRef", result.bankRef(), "amount", amount));
        } else {
            account.releaseReservation(amount);
            transactionRepository.save(
                    PaymentTransaction.failure(payment, account, amount, result.bankRef(), result.failureReason()));
            stateMachine.transition(payment, PaymentStatus.FAILED, null, "Bank rejected: " + result.failureReason());
            audit(AuditAction.PAYMENT_FAILED, payment, Map.of("bankRef", result.bankRef(), "reason", result.failureReason()));
        }
    }

    private void audit(AuditAction action, PaymentRequest payment, Map<String, Object> details) {
        auditService.record(AuditEvent.forPayment(action, null, payment.getId(), details));
    }

    private static BankTransferRequest toBankRequest(PaymentRequest payment) {
        return new BankTransferRequest(
                payment.getReferenceNo(),
                payment.getAmount(),
                payment.getSourceAccount().getCurrency(),
                payment.getSourceAccount().getAccountNumber(),
                payment.getVendor().getAccountNumber(),
                payment.getVendor().getIfscCode());
    }
}
