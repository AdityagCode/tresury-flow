package com.treasuryflow.service.impl;

import com.treasuryflow.bank.BankGateway;
import com.treasuryflow.bank.BankTransferRequest;
import com.treasuryflow.bank.BankTransferResult;
import com.treasuryflow.bank.BankUnavailableException;
import com.treasuryflow.dto.AuditEvent;
import com.treasuryflow.entity.BankAccount;
import com.treasuryflow.entity.PaymentRequest;
import com.treasuryflow.entity.PaymentTransaction;
import com.treasuryflow.entity.User;
import com.treasuryflow.enums.AuditAction;
import com.treasuryflow.enums.PaymentStatus;
import com.treasuryflow.enums.Role;
import com.treasuryflow.enums.TransactionStatus;
import com.treasuryflow.repository.PaymentRequestRepository;
import com.treasuryflow.repository.PaymentStatusHistoryRepository;
import com.treasuryflow.repository.PaymentTransactionRepository;
import com.treasuryflow.service.AuditService;
import com.treasuryflow.statemachine.PaymentStateMachine;
import com.treasuryflow.support.TestData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.transaction.PlatformTransactionManager;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PaymentProcessingServiceImplTest {

    private static final Long ID = 1L;
    private static final String REFERENCE = "PAY-2026-000001";
    private static final BigDecimal AMOUNT = new BigDecimal("200000.00");

    @Mock
    private PaymentRequestRepository paymentRepository;
    @Mock
    private PaymentTransactionRepository transactionRepository;
    @Mock
    private PaymentStatusHistoryRepository historyRepository;
    @Mock
    private BankGateway bankGateway;
    @Mock
    private AuditService auditService;
    @Mock
    private PlatformTransactionManager transactionManager;

    private PaymentProcessingServiceImpl processingService;
    private final User employee = TestData.user(2L, Role.EMPLOYEE, "hash");

    @BeforeEach
    void setUp() {
        processingService = new PaymentProcessingServiceImpl(paymentRepository, transactionRepository,
                new PaymentStateMachine(historyRepository), bankGateway, auditService, transactionManager);
    }

    @Test
    void acceptedTransferCompletesThePaymentAndDebitsTheAccount() {
        PaymentRequest payment = given(approved());
        when(bankGateway.transfer(any())).thenReturn(BankTransferResult.accepted("SIMBANK0000000001"));

        processingService.process(ID);

        BankAccount account = payment.getSourceAccount();
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.COMPLETED);
        assertThat(account.getBalance()).isEqualByComparingTo("2300000.00");
        assertThat(account.getReservedAmount()).isZero();
        PaymentTransaction transaction = savedTransaction();
        assertThat(transaction.getStatus()).isEqualTo(TransactionStatus.SUCCESS);
        assertThat(transaction.getBankRef()).isEqualTo("SIMBANK0000000001");
        assertThat(transaction.getBalanceAfter()).isEqualByComparingTo("2300000.00");
        assertThat(auditedAction()).isEqualTo(AuditAction.PAYMENT_COMPLETED);
        verify(historyRepository, times(2)).save(any()); // PROCESSING, then COMPLETED
    }

    @Test
    void rejectedTransferFailsThePaymentAndReleasesTheReservation() {
        PaymentRequest payment = given(approved());
        when(bankGateway.transfer(any()))
                .thenReturn(BankTransferResult.rejected("SIMBANK0000000002", "Beneficiary account is closed"));

        processingService.process(ID);

        BankAccount account = payment.getSourceAccount();
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.FAILED);
        assertThat(account.getBalance()).isEqualByComparingTo("2500000.00");
        assertThat(account.getReservedAmount()).isZero();
        PaymentTransaction transaction = savedTransaction();
        assertThat(transaction.getStatus()).isEqualTo(TransactionStatus.FAILED);
        assertThat(transaction.getFailureReason()).isEqualTo("Beneficiary account is closed");
        assertThat(auditedAction()).isEqualTo(AuditAction.PAYMENT_FAILED);
    }

    @Test
    void sendsThePaymentDetailsToTheBank() {
        given(approved());
        when(bankGateway.transfer(any())).thenReturn(BankTransferResult.accepted("SIMBANK0000000001"));

        processingService.process(ID);

        ArgumentCaptor<BankTransferRequest> sent = ArgumentCaptor.forClass(BankTransferRequest.class);
        verify(bankGateway).transfer(sent.capture());
        assertThat(sent.getValue().reference()).isEqualTo(REFERENCE);
        assertThat(sent.getValue().amount()).isEqualByComparingTo(AMOUNT);
        assertThat(sent.getValue().currency()).isEqualTo("INR");
    }

    @Test
    void bankOutageLeavesThePaymentProcessingWithFundsStillReserved() {
        PaymentRequest payment = given(approved());
        when(bankGateway.transfer(any())).thenThrow(new BankUnavailableException("timeout", null));

        processingService.process(ID);

        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.PROCESSING);
        assertThat(payment.getSourceAccount().getReservedAmount()).isEqualByComparingTo(AMOUNT);
        verify(transactionRepository, never()).save(any());
    }

    @Test
    void stuckProcessingPaymentIsSentAgainAndSettled() {
        PaymentRequest payment = given(processing());
        when(bankGateway.transfer(any())).thenReturn(BankTransferResult.accepted("SIMBANK0000000001"));

        processingService.process(ID);

        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.COMPLETED);
    }

    @Test
    void paymentsInOtherStatusesAreLeftAlone() {
        PaymentRequest payment = given(TestData.payment(ID, employee, "200000.00")); // PENDING_REVIEW

        processingService.process(ID);

        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.PENDING_REVIEW);
        verifyNoInteractions(bankGateway);
    }

    @Test
    void paymentClaimedByAnotherWorkerIsSkipped() {
        given(approved());
        when(historyRepository.save(any())).thenThrow(new OptimisticLockingFailureException("version changed"));

        processingService.process(ID);

        verifyNoInteractions(bankGateway);
    }

    @Test
    void settlementIsRetriedAfterAConcurrentAccountUpdate() {
        // Each transaction reloads the payment, as the database would.
        when(paymentRepository.findById(ID)).thenAnswer(invocation -> Optional.of(processing()));
        when(bankGateway.transfer(any())).thenReturn(BankTransferResult.accepted("SIMBANK0000000001"));
        when(transactionRepository.save(any()))
                .thenThrow(new OptimisticLockingFailureException("account version changed"))
                .thenAnswer(invocation -> invocation.getArgument(0));

        processingService.process(ID);

        verify(transactionRepository, times(2)).save(any());
        assertThat(auditedAction()).isEqualTo(AuditAction.PAYMENT_COMPLETED);
    }

    @Test
    void settlementGivesUpAfterThreeConflictsAndLeavesItForRecovery() {
        when(paymentRepository.findById(ID)).thenAnswer(invocation -> Optional.of(processing()));
        when(bankGateway.transfer(any())).thenReturn(BankTransferResult.accepted("SIMBANK0000000001"));
        when(transactionRepository.save(any())).thenThrow(new OptimisticLockingFailureException("conflict"));

        processingService.process(ID);

        verify(transactionRepository, times(PaymentProcessingServiceImpl.MAX_SETTLE_ATTEMPTS)).save(any());
        verify(auditService, never()).record(any());
    }

    private PaymentRequest given(PaymentRequest payment) {
        when(paymentRepository.findById(ID)).thenReturn(Optional.of(payment));
        return payment;
    }

    /** An approved payment with its funds reserved, as the approval leaves it. */
    private PaymentRequest approved() {
        PaymentRequest payment = TestData.payment(ID, employee, AMOUNT.toPlainString());
        payment.assignReferenceNo(REFERENCE);
        payment.transitionTo(PaymentStatus.PENDING_APPROVAL);
        payment.transitionTo(PaymentStatus.APPROVED);
        payment.getSourceAccount().reserve(AMOUNT);
        return payment;
    }

    private PaymentRequest processing() {
        PaymentRequest payment = approved();
        payment.transitionTo(PaymentStatus.PROCESSING);
        return payment;
    }

    private PaymentTransaction savedTransaction() {
        ArgumentCaptor<PaymentTransaction> saved = ArgumentCaptor.forClass(PaymentTransaction.class);
        verify(transactionRepository).save(saved.capture());
        return saved.getValue();
    }

    private AuditAction auditedAction() {
        ArgumentCaptor<AuditEvent> audit = ArgumentCaptor.forClass(AuditEvent.class);
        verify(auditService).record(audit.capture());
        return audit.getValue().action();
    }
}
