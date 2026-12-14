package com.treasuryflow.service.impl;

import com.treasuryflow.dto.request.ApprovePaymentRequest;
import com.treasuryflow.dto.request.RejectPaymentRequest;
import com.treasuryflow.dto.response.PaymentDetailResponse;
import com.treasuryflow.entity.PaymentRequest;
import com.treasuryflow.entity.User;
import com.treasuryflow.enums.PaymentStatus;
import com.treasuryflow.enums.Role;
import com.treasuryflow.exception.ConflictException;
import com.treasuryflow.event.PaymentApprovedEvent;
import com.treasuryflow.exception.ForbiddenOperationException;
import com.treasuryflow.exception.InsufficientFundsException;
import com.treasuryflow.exception.ResourceNotFoundException;
import com.treasuryflow.mapper.PaymentMapper;
import com.treasuryflow.repository.PaymentRequestRepository;
import com.treasuryflow.repository.PaymentStatusHistoryRepository;
import com.treasuryflow.repository.PaymentTransactionRepository;
import com.treasuryflow.repository.RiskCheckResultRepository;
import com.treasuryflow.repository.UserRepository;
import com.treasuryflow.security.AuthenticatedUser;
import com.treasuryflow.service.AuditService;
import com.treasuryflow.statemachine.PaymentStateMachine;
import com.treasuryflow.support.TestData;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.context.ApplicationEventPublisher;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ApprovalServiceImplTest {

    private static final BigDecimal LOW_LIMIT = new BigDecimal("100000.00");
    private static final BigDecimal HIGH_LIMIT = new BigDecimal("500000.00");

    @Mock
    private PaymentRequestRepository paymentRepository;
    @Mock
    private PaymentStatusHistoryRepository historyRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private RiskCheckResultRepository riskResultRepository;
    @Mock
    private PaymentTransactionRepository transactionRepository;
    @Mock
    private AuditService auditService;
    @Mock
    private ApplicationEventPublisher events;

    private ApprovalServiceImpl approvalService;

    private final User employee = TestData.user(2L, Role.EMPLOYEE, "hash");
    private final User financeManager = TestData.user(4L, Role.FINANCE_MANAGER, "hash");
    private final User lowApprover = TestData.user(5L, Role.APPROVER, "hash", LOW_LIMIT);
    private final User highApprover = TestData.user(6L, Role.APPROVER, "hash", HIGH_LIMIT);

    @BeforeEach
    void setUp() {
        PaymentStateMachine stateMachine = new PaymentStateMachine(historyRepository);
        PaymentLookup lookup = new PaymentLookup(paymentRepository, historyRepository, riskResultRepository,
                transactionRepository, userRepository, new PaymentMapper());
        approvalService = new ApprovalServiceImpl(stateMachine, lookup, auditService, events);

        when(historyRepository.findByPaymentIdOrderByChangedAtAscIdAsc(any())).thenReturn(List.of());
        for (User user : List.of(employee, financeManager, lowApprover, highApprover)) {
            when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));
        }
    }

    @Test
    void approverWithEnoughAuthorityApproves() {
        PaymentRequest payment = awaitingApproval("200000.00");

        PaymentDetailResponse result = approvalService.approve(payment.getId(), ApprovePaymentRequest.empty(),
                principal(highApprover));

        assertThat(result.status()).isEqualTo(PaymentStatus.APPROVED);
        assertThat(payment.getApprovedBy()).isSameAs(highApprover);
        verify(auditService).record(any());
    }

    @Test
    void approvalReservesTheFundsAndStartsProcessing() {
        PaymentRequest payment = awaitingApproval("200000.00");

        approvalService.approve(payment.getId(), ApprovePaymentRequest.empty(), principal(highApprover));

        assertThat(payment.getSourceAccount().getReservedAmount()).isEqualByComparingTo("200000.00");
        assertThat(payment.getSourceAccount().getAvailableBalance()).isEqualByComparingTo("2300000.00");
        verify(events).publishEvent(new PaymentApprovedEvent(payment.getId()));
    }

    @Test
    void approvalIsRefusedWhenTheBalanceNoLongerCoversThePayment() {
        PaymentRequest payment = awaitingApproval("200000.00");
        payment.getSourceAccount().reserve(new BigDecimal("2400000.00")); // other approved payments

        assertThatThrownBy(() -> approvalService.approve(payment.getId(), ApprovePaymentRequest.empty(),
                principal(highApprover)))
                .isInstanceOf(InsufficientFundsException.class)
                .hasMessage("Available balance 1,00,000.00 in Account 1 is less than 2,00,000.00");

        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.PENDING_APPROVAL);
        assertThat(payment.getSourceAccount().getReservedAmount()).isEqualByComparingTo("2400000.00");
        verify(events, never()).publishEvent(any());
    }

    @Test
    void refusedApprovalReservesNothing() {
        PaymentRequest payment = awaitingApproval("200000.00");

        assertThatThrownBy(() -> approvalService.approve(payment.getId(), ApprovePaymentRequest.empty(),
                principal(lowApprover)))
                .isInstanceOf(ForbiddenOperationException.class);

        assertThat(payment.getSourceAccount().getReservedAmount()).isZero();
        verify(events, never()).publishEvent(any());
    }

    @Test
    void amountExactlyAtTheLimitIsAllowed() {
        PaymentRequest payment = awaitingApproval("100000.00");

        approvalService.approve(payment.getId(), ApprovePaymentRequest.empty(), principal(lowApprover));

        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.APPROVED);
    }

    @Test
    void amountAboveTheLimitIsRefused() {
        PaymentRequest payment = awaitingApproval("200000.00");

        assertThatThrownBy(() -> approvalService.approve(payment.getId(), ApprovePaymentRequest.empty(),
                principal(lowApprover)))
                .isInstanceOf(ForbiddenOperationException.class)
                .hasMessage("Amount 200000.00 exceeds your approval limit of 100000.00");

        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.PENDING_APPROVAL);
        assertThat(payment.getApprovedBy()).isNull();
    }

    @Test
    void limitIsReadFromTheDatabaseNotTheToken() {
        PaymentRequest payment = awaitingApproval("200000.00");
        User demoted = TestData.user(6L, Role.APPROVER, "hash", LOW_LIMIT);
        when(userRepository.findById(6L)).thenReturn(Optional.of(demoted));

        assertThatThrownBy(() -> approvalService.approve(payment.getId(), ApprovePaymentRequest.empty(),
                principal(highApprover)))
                .isInstanceOf(ForbiddenOperationException.class);
    }

    @Test
    void nobodyCanApproveTheirOwnRequest() {
        PaymentRequest ownRequest = TestData.payment(10L, highApprover, "50000.00");
        moveToPendingApproval(ownRequest);
        givenVisible(ownRequest);

        assertThatThrownBy(() -> approvalService.approve(ownRequest.getId(), ApprovePaymentRequest.empty(),
                principal(highApprover)))
                .isInstanceOf(ForbiddenOperationException.class)
                .hasMessage("You cannot approve or reject your own request");
        assertThat(ownRequest.getStatus()).isEqualTo(PaymentStatus.PENDING_APPROVAL);
    }

    @Test
    void theReviewerCannotAlsoApprove() {
        PaymentRequest payment = TestData.payment(11L, employee, "50000.00");
        payment.recordReviewer(highApprover);
        payment.transitionTo(PaymentStatus.PENDING_APPROVAL);
        givenVisible(payment);

        assertThatThrownBy(() -> approvalService.approve(payment.getId(), ApprovePaymentRequest.empty(),
                principal(highApprover)))
                .isInstanceOf(ForbiddenOperationException.class)
                .hasMessageContaining("You reviewed this request");
    }

    @Test
    void paymentStillAwaitingReviewCannotBeApproved() {
        PaymentRequest payment = TestData.payment(12L, employee, "50000.00");
        givenVisible(payment);

        assertThatThrownBy(() -> approvalService.approve(payment.getId(), ApprovePaymentRequest.empty(),
                principal(highApprover)))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("not awaiting approval");
        verify(historyRepository, never()).save(any());
    }

    @Test
    void alreadyApprovedPaymentCannotBeApprovedAgain() {
        PaymentRequest payment = awaitingApproval("50000.00");
        approvalService.approve(payment.getId(), ApprovePaymentRequest.empty(), principal(highApprover));

        assertThatThrownBy(() -> approvalService.approve(payment.getId(), ApprovePaymentRequest.empty(),
                principal(lowApprover)))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void disabledApproverIsRefused() {
        PaymentRequest payment = awaitingApproval("50000.00");
        highApprover.setActive(false);

        assertThatThrownBy(() -> approvalService.approve(payment.getId(), ApprovePaymentRequest.empty(),
                principal(highApprover)))
                .isInstanceOf(ForbiddenOperationException.class);
    }

    @Test
    void paymentTheApproverCannotSeeIsNotFound() {
        when(paymentRepository.findOne(any(Specification.class))).thenReturn(Optional.empty());

        assertThatThrownBy(() -> approvalService.approve(99L, ApprovePaymentRequest.empty(), principal(highApprover)))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void rejectRecordsTheReason() {
        PaymentRequest payment = awaitingApproval("50000.00");

        PaymentDetailResponse result = approvalService.reject(payment.getId(),
                new RejectPaymentRequest("  Vendor invoice does not match  "), principal(lowApprover));

        assertThat(result.status()).isEqualTo(PaymentStatus.REJECTED);
        assertThat(payment.getRejectionReason()).isEqualTo("Vendor invoice does not match");
    }

    @Test
    void rejectIsNotLimitedByAmount() {
        PaymentRequest payment = awaitingApproval("900000.00");

        approvalService.reject(payment.getId(), new RejectPaymentRequest("Too large"), principal(lowApprover));

        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.REJECTED);
    }

    @Test
    void nobodyCanRejectTheirOwnRequest() {
        PaymentRequest ownRequest = TestData.payment(13L, lowApprover, "50000.00");
        moveToPendingApproval(ownRequest);
        givenVisible(ownRequest);

        assertThatThrownBy(() -> approvalService.reject(ownRequest.getId(), new RejectPaymentRequest("No"),
                principal(lowApprover)))
                .isInstanceOf(ForbiddenOperationException.class);
    }

    private PaymentRequest awaitingApproval(String amount) {
        PaymentRequest payment = TestData.payment(1L, employee, amount);
        payment.recordReviewer(financeManager);
        moveToPendingApproval(payment);
        givenVisible(payment);
        return payment;
    }

    private static void moveToPendingApproval(PaymentRequest payment) {
        payment.transitionTo(PaymentStatus.PENDING_APPROVAL);
    }

    private void givenVisible(PaymentRequest payment) {
        when(paymentRepository.findOne(any(Specification.class))).thenReturn(Optional.of(payment));
    }

    private static AuthenticatedUser principal(User user) {
        return new AuthenticatedUser(user.getId(), user.getEmail(), user.getRole());
    }
}
