package com.treasuryflow.statemachine;

import com.treasuryflow.entity.BankAccount;
import com.treasuryflow.entity.PaymentRequest;
import com.treasuryflow.entity.PaymentStatusHistory;
import com.treasuryflow.entity.User;
import com.treasuryflow.entity.Vendor;
import com.treasuryflow.enums.PaymentStatus;
import com.treasuryflow.enums.Role;
import com.treasuryflow.exception.InvalidStatusTransitionException;
import com.treasuryflow.repository.PaymentStatusHistoryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;

import static com.treasuryflow.enums.PaymentStatus.APPROVED;
import static com.treasuryflow.enums.PaymentStatus.COMPLETED;
import static com.treasuryflow.enums.PaymentStatus.FAILED;
import static com.treasuryflow.enums.PaymentStatus.PENDING_APPROVAL;
import static com.treasuryflow.enums.PaymentStatus.PENDING_REVIEW;
import static com.treasuryflow.enums.PaymentStatus.PROCESSING;
import static com.treasuryflow.enums.PaymentStatus.REJECTED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class PaymentStateMachineTest {

    @Mock
    private PaymentStatusHistoryRepository historyRepository;

    @InjectMocks
    private PaymentStateMachine stateMachine;

    private User employee;
    private User financeManager;
    private User approver;
    private PaymentRequest payment;

    @BeforeEach
    void setUp() {
        employee = User.create("Ravi Kumar", "ravi@test", "hash", Role.EMPLOYEE, null);
        financeManager = User.create("Farah Khan", "finance@test", "hash", Role.FINANCE_MANAGER, null);
        approver = User.create("Priya Iyer", "approver@test", "hash", Role.APPROVER, new BigDecimal("500000.00"));

        Vendor vendor = Vendor.create("XYZ Software", "912010012345678", "UTIB0000123");
        BankAccount account = BankAccount.open("Operating", "HDFC Bank", "50100012345678", "INR",
                new BigDecimal("2500000.00"), new BigDecimal("1000000.00"));
        payment = PaymentRequest.create("PAY-2026-000001", vendor, account,
                new BigDecimal("200000.00"), "Software subscription", employee, "key-1");
    }

    @Test
    void newPaymentStartsInPendingReview() {
        assertThat(payment.getStatus()).isEqualTo(PENDING_REVIEW);
    }

    @Test
    void recordCreationWritesFirstHistoryRowWithNoPreviousStatus() {
        stateMachine.recordCreation(payment, employee);

        PaymentStatusHistory entry = captureSingleHistoryEntry();
        assertThat(entry.getFromStatus()).isNull();
        assertThat(entry.getToStatus()).isEqualTo(PENDING_REVIEW);
        assertThat(entry.getChangedBy()).isSameAs(employee);
    }

    @Test
    void validTransitionChangesStatusAndRecordsWhoDidIt() {
        stateMachine.transition(payment, PENDING_APPROVAL, financeManager, "Looks fine");

        assertThat(payment.getStatus()).isEqualTo(PENDING_APPROVAL);
        PaymentStatusHistory entry = captureSingleHistoryEntry();
        assertThat(entry.getFromStatus()).isEqualTo(PENDING_REVIEW);
        assertThat(entry.getToStatus()).isEqualTo(PENDING_APPROVAL);
        assertThat(entry.getChangedBy()).isSameAs(financeManager);
        assertThat(entry.getRemarks()).isEqualTo("Looks fine");
    }

    @Test
    void fullHappyPathRecordsEveryStep() {
        stateMachine.transition(payment, PENDING_APPROVAL, financeManager, "Forwarded");
        stateMachine.transition(payment, APPROVED, approver, "Approved");
        stateMachine.transition(payment, PROCESSING, null, "Sent to bank");
        stateMachine.transition(payment, COMPLETED, null, "Bank confirmed");

        assertThat(payment.getStatus()).isEqualTo(COMPLETED);
        ArgumentCaptor<PaymentStatusHistory> captor = ArgumentCaptor.forClass(PaymentStatusHistory.class);
        verify(historyRepository, times(4)).save(captor.capture());
        List<PaymentStatus> recordedTargets = captor.getAllValues().stream()
                .map(PaymentStatusHistory::getToStatus)
                .toList();
        assertThat(recordedTargets).containsExactly(PENDING_APPROVAL, APPROVED, PROCESSING, COMPLETED);
    }

    @Test
    void systemChangesAreRecordedWithoutAUser() {
        moveTo(APPROVED);

        stateMachine.transition(payment, PROCESSING, null, "Sent to bank");

        ArgumentCaptor<PaymentStatusHistory> captor = ArgumentCaptor.forClass(PaymentStatusHistory.class);
        verify(historyRepository, times(3)).save(captor.capture());
        assertThat(captor.getValue().getChangedBy()).isNull();
    }

    @Test
    void skippingStepsIsRefusedAndChangesNothing() {
        assertThatThrownBy(() -> stateMachine.transition(payment, COMPLETED, approver, "Skip ahead"))
                .isInstanceOf(InvalidStatusTransitionException.class)
                .hasMessage("Payment cannot move from PENDING_REVIEW to COMPLETED");

        assertThat(payment.getStatus()).isEqualTo(PENDING_REVIEW);
        verify(historyRepository, never()).save(any());
    }

    @Test
    void approvingBeforeReviewIsRefused() {
        assertThatThrownBy(() -> stateMachine.transition(payment, APPROVED, approver, "Approve early"))
                .isInstanceOf(InvalidStatusTransitionException.class);

        assertThat(payment.getStatus()).isEqualTo(PENDING_REVIEW);
    }

    @Test
    void rejectedPaymentCannotMoveAgain() {
        stateMachine.transition(payment, REJECTED, financeManager, "Missing invoice");

        assertThatThrownBy(() -> stateMachine.transition(payment, PENDING_APPROVAL, financeManager, "Retry"))
                .isInstanceOf(InvalidStatusTransitionException.class);
        assertThat(payment.getStatus()).isEqualTo(REJECTED);
    }

    @Test
    void failedPaymentCannotBeCompletedLater() {
        moveTo(PROCESSING);
        stateMachine.transition(payment, FAILED, null, "Bank declined");

        assertThatThrownBy(() -> stateMachine.transition(payment, COMPLETED, null, "Late success"))
                .isInstanceOf(InvalidStatusTransitionException.class);
        assertThat(payment.getStatus()).isEqualTo(FAILED);
    }

    @Test
    void exceptionReportsBothStatuses() {
        assertThatThrownBy(() -> stateMachine.transition(payment, PROCESSING, null, "Too early"))
                .isInstanceOfSatisfying(InvalidStatusTransitionException.class, ex -> {
                    assertThat(ex.getFrom()).isEqualTo(PENDING_REVIEW);
                    assertThat(ex.getTo()).isEqualTo(PROCESSING);
                });
    }

    /** Walks the payment along the happy path until it reaches {@code target}. */
    private void moveTo(PaymentStatus target) {
        List<PaymentStatus> happyPath = List.of(PENDING_APPROVAL, APPROVED, PROCESSING, COMPLETED);
        for (PaymentStatus next : happyPath) {
            stateMachine.transition(payment, next, null, "setup");
            if (next == target) {
                return;
            }
        }
    }

    private PaymentStatusHistory captureSingleHistoryEntry() {
        ArgumentCaptor<PaymentStatusHistory> captor = ArgumentCaptor.forClass(PaymentStatusHistory.class);
        verify(historyRepository).save(captor.capture());
        return captor.getValue();
    }
}
