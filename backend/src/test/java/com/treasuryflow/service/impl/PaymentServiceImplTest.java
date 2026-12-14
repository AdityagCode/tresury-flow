package com.treasuryflow.service.impl;

import com.treasuryflow.config.BusinessProperties;
import com.treasuryflow.dto.AuditEvent;
import com.treasuryflow.dto.PaymentCreationResult;
import com.treasuryflow.dto.request.CreatePaymentRequest;
import com.treasuryflow.dto.request.ReviewPaymentRequest;
import com.treasuryflow.dto.response.PaymentDetailResponse;
import com.treasuryflow.entity.BankAccount;
import com.treasuryflow.entity.PaymentRequest;
import com.treasuryflow.entity.PaymentStatusHistory;
import com.treasuryflow.entity.RiskCheckResult;
import com.treasuryflow.entity.User;
import com.treasuryflow.enums.AuditAction;
import com.treasuryflow.enums.PaymentStatus;
import com.treasuryflow.enums.RiskAction;
import com.treasuryflow.enums.ReviewDecision;
import com.treasuryflow.enums.Role;
import com.treasuryflow.exception.ConflictException;
import com.treasuryflow.exception.ForbiddenOperationException;
import com.treasuryflow.exception.IdempotencyKeyReusedException;
import com.treasuryflow.exception.InvalidRequestException;
import com.treasuryflow.exception.ResourceNotFoundException;
import com.treasuryflow.exception.RiskCheckFailedException;
import com.treasuryflow.repository.RiskCheckResultRepository;
import com.treasuryflow.risk.RiskAssessment;
import com.treasuryflow.risk.RiskCheck;
import com.treasuryflow.risk.RiskEngine;
import com.treasuryflow.mapper.PaymentMapper;
import com.treasuryflow.repository.BankAccountRepository;
import com.treasuryflow.repository.PaymentRequestRepository;
import com.treasuryflow.repository.PaymentStatusHistoryRepository;
import com.treasuryflow.repository.PaymentTransactionRepository;
import com.treasuryflow.repository.UserRepository;
import com.treasuryflow.repository.VendorRepository;
import com.treasuryflow.security.AuthenticatedUser;
import com.treasuryflow.service.AuditService;
import com.treasuryflow.statemachine.PaymentStateMachine;
import com.treasuryflow.util.BusinessCalendar;
import com.treasuryflow.support.TestData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PaymentServiceImplTest {

    private static final String KEY = "3f2b8c1e-7d4a-4c1b-9e2f-0a1b2c3d4e5f";
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-14T10:00:00Z"), ZoneOffset.UTC);

    @Mock
    private PaymentRequestRepository paymentRepository;
    @Mock
    private VendorRepository vendorRepository;
    @Mock
    private BankAccountRepository bankAccountRepository;
    @Mock
    private PaymentStatusHistoryRepository historyRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private RiskCheckResultRepository riskResultRepository;
    @Mock
    private PaymentTransactionRepository transactionRepository;
    @Mock
    private RiskEngine riskEngine;
    @Mock
    private AuditService auditService;

    private PaymentServiceImpl paymentService;

    private final User employee = TestData.user(2L, Role.EMPLOYEE, "hash");
    private final User otherEmployee = TestData.user(3L, Role.EMPLOYEE, "hash");
    private final User financeManager = TestData.user(4L, Role.FINANCE_MANAGER, "hash");

    @BeforeEach
    void setUp() {
        PaymentMapper mapper = new PaymentMapper();
        PaymentLookup lookup = new PaymentLookup(paymentRepository, historyRepository, riskResultRepository,
                transactionRepository,
                userRepository, mapper);
        paymentService = new PaymentServiceImpl(paymentRepository, vendorRepository, bankAccountRepository,
                riskResultRepository, new PaymentStateMachine(historyRepository), riskEngine, lookup, mapper,
                auditService,
                new BusinessCalendar(new BusinessProperties(ZoneId.of("Asia/Kolkata")), CLOCK), CLOCK);

        when(riskEngine.assess(any())).thenReturn(new RiskAssessment(List.of(
                new RiskCheck("BLOCKLIST", RiskAction.BLOCK, true, "Vendor is not blocklisted"))));
        when(historyRepository.findByPaymentIdOrderByChangedAtAscIdAsc(any())).thenReturn(List.of());
        for (User user : List.of(employee, otherEmployee, financeManager)) {
            when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));
        }
    }

    @Nested
    class Create {

        private final CreatePaymentRequest request =
                new CreatePaymentRequest(4L, 1L, new BigDecimal("200000.00"), "Software subscription");

        @BeforeEach
        void givenVendorAndAccount() {
            when(vendorRepository.findById(4L)).thenReturn(Optional.of(TestData.vendor(4L)));
            when(bankAccountRepository.findById(1L)).thenReturn(Optional.of(TestData.account(1L)));
            when(paymentRepository.findByCreatedByIdAndIdempotencyKey(anyLong(), anyString()))
                    .thenReturn(Optional.empty());
            when(paymentRepository.save(any(PaymentRequest.class))).thenAnswer(invocation -> {
                PaymentRequest saved = invocation.getArgument(0);
                ReflectionTestUtils.setField(saved, "id", 123L);
                return saved;
            });
        }

        @Test
        void newRequestStartsInPendingReviewWithAReferenceNumber() {
            PaymentCreationResult result = paymentService.create(request, KEY, principal(employee));

            assertThat(result.created()).isTrue();
            assertThat(result.payment().status()).isEqualTo(PaymentStatus.PENDING_REVIEW);
            assertThat(result.payment().referenceNo()).isEqualTo("PAY-2026-000123");
            assertThat(result.payment().createdBy().id()).isEqualTo(2L);
        }

        @Test
        void creationIsTheFirstHistoryEntryAndIsAudited() {
            paymentService.create(request, KEY, principal(employee));

            ArgumentCaptor<PaymentStatusHistory> history = ArgumentCaptor.forClass(PaymentStatusHistory.class);
            verify(historyRepository).save(history.capture());
            assertThat(history.getValue().getFromStatus()).isNull();
            assertThat(history.getValue().getToStatus()).isEqualTo(PaymentStatus.PENDING_REVIEW);
            verify(auditService).record(any());
        }

        @Test
        void retryWithTheSameKeyReturnsTheExistingPayment() {
            PaymentRequest earlier = TestData.payment(50L, employee, "200000.00");
            when(paymentRepository.findByCreatedByIdAndIdempotencyKey(2L, KEY)).thenReturn(Optional.of(earlier));

            PaymentCreationResult result = paymentService.create(request, KEY, principal(employee));

            assertThat(result.created()).isFalse();
            assertThat(result.payment().id()).isEqualTo(50L);
            verify(paymentRepository, never()).save(any());
        }

        @Test
        void sameKeyWithDifferentDetailsIsRefused() {
            PaymentRequest earlier = TestData.payment(50L, employee, "999.00");
            when(paymentRepository.findByCreatedByIdAndIdempotencyKey(2L, KEY)).thenReturn(Optional.of(earlier));

            assertThatThrownBy(() -> paymentService.create(request, KEY, principal(employee)))
                    .isInstanceOf(IdempotencyKeyReusedException.class);
        }

        @Test
        void malformedIdempotencyKeyIsRefused() {
            assertThatThrownBy(() -> paymentService.create(request, "short", principal(employee)))
                    .isInstanceOf(InvalidRequestException.class)
                    .hasMessageContaining("Idempotency-Key");
        }

        @Test
        void unknownVendorIsRefused() {
            when(vendorRepository.findById(4L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> paymentService.create(request, KEY, principal(employee)))
                    .isInstanceOf(InvalidRequestException.class)
                    .hasMessage("Vendor 4 does not exist");
        }

        @Test
        void failedBlockRuleRefusesThePaymentAndSavesNothing() {
            when(riskEngine.assess(any())).thenReturn(new RiskAssessment(List.of(
                    new RiskCheck("BLOCKLIST", RiskAction.BLOCK, false, "Vendor X is blocklisted"),
                    new RiskCheck("DUPLICATE", RiskAction.FLAG, false, "Possible duplicate"))));

            assertThatThrownBy(() -> paymentService.create(request, KEY, principal(employee)))
                    .isInstanceOfSatisfying(RiskCheckFailedException.class, ex -> {
                        assertThat(ex.getDetails()).extracting(RiskCheck::ruleCode).containsExactly("BLOCKLIST");
                        assertThat(ex.getMessage()).contains("Vendor X is blocklisted");
                    });

            verify(paymentRepository, never()).save(any());
            verify(riskResultRepository, never()).saveAll(any());
            ArgumentCaptor<AuditEvent> audit = ArgumentCaptor.forClass(AuditEvent.class);
            verify(auditService).record(audit.capture());
            assertThat(audit.getValue().action()).isEqualTo(AuditAction.PAYMENT_BLOCKED);
        }

        @Test
        void failedFlagRuleStillCreatesThePaymentAndKeepsTheResults() {
            when(riskEngine.assess(any())).thenReturn(new RiskAssessment(List.of(
                    new RiskCheck("BLOCKLIST", RiskAction.BLOCK, true, "Vendor is not blocklisted"),
                    new RiskCheck("DUPLICATE", RiskAction.FLAG, false, "Possible duplicate"))));

            PaymentCreationResult result = paymentService.create(request, KEY, principal(employee));

            assertThat(result.created()).isTrue();
            @SuppressWarnings("unchecked")
            ArgumentCaptor<List<RiskCheckResult>> saved = ArgumentCaptor.forClass(List.class);
            verify(riskResultRepository).saveAll(saved.capture());
            assertThat(saved.getValue())
                    .extracting(RiskCheckResult::getRuleCode, RiskCheckResult::isPassed)
                    .containsExactly(tuple("BLOCKLIST", true), tuple("DUPLICATE", false));
        }

        @Test
        void inactiveSourceAccountIsRefused() {
            BankAccount closed = TestData.account(1L);
            closed.setActive(false);
            when(bankAccountRepository.findById(1L)).thenReturn(Optional.of(closed));

            assertThatThrownBy(() -> paymentService.create(request, KEY, principal(employee)))
                    .isInstanceOf(InvalidRequestException.class)
                    .hasMessageContaining("inactive");
            verify(paymentRepository, never()).save(any());
        }
    }

    @Nested
    class Cancel {

        @Test
        void requesterCancelsTheirPendingRequest() {
            PaymentRequest payment = givenVisible(TestData.payment(1L, employee, "5000.00"));

            PaymentDetailResponse result = paymentService.cancel(payment.getId(), principal(employee));

            assertThat(result.status()).isEqualTo(PaymentStatus.CANCELLED);
        }

        @Test
        void onlyTheRequesterCanCancel() {
            PaymentRequest payment = givenVisible(TestData.payment(1L, otherEmployee, "5000.00"));

            assertThatThrownBy(() -> paymentService.cancel(payment.getId(), principal(employee)))
                    .isInstanceOf(ForbiddenOperationException.class);
            assertThat(payment.getStatus()).isEqualTo(PaymentStatus.PENDING_REVIEW);
        }

        @Test
        void requestAlreadyForwardedCannotBeCancelled() {
            PaymentRequest payment = givenVisible(TestData.payment(1L, employee, "5000.00"));
            payment.transitionTo(PaymentStatus.PENDING_APPROVAL);

            assertThatThrownBy(() -> paymentService.cancel(payment.getId(), principal(employee)))
                    .isInstanceOf(ConflictException.class)
                    .hasMessageContaining("current status: PENDING_APPROVAL");
        }
    }

    @Nested
    class Review {

        @Test
        void forwardingMovesToPendingApprovalAndRecordsTheReviewer() {
            PaymentRequest payment = givenVisible(TestData.payment(1L, employee, "5000.00"));

            PaymentDetailResponse result = paymentService.review(payment.getId(),
                    new ReviewPaymentRequest(ReviewDecision.FORWARD, null), principal(financeManager));

            assertThat(result.status()).isEqualTo(PaymentStatus.PENDING_APPROVAL);
            assertThat(result.reviewedBy().id()).isEqualTo(4L);
        }

        @Test
        void rejectingNeedsRemarks() {
            PaymentRequest payment = givenVisible(TestData.payment(1L, employee, "5000.00"));

            assertThatThrownBy(() -> paymentService.review(payment.getId(),
                    new ReviewPaymentRequest(ReviewDecision.REJECT, "  "), principal(financeManager)))
                    .isInstanceOf(InvalidRequestException.class);
            assertThat(payment.getStatus()).isEqualTo(PaymentStatus.PENDING_REVIEW);
        }

        @Test
        void rejectingRecordsTheReason() {
            PaymentRequest payment = givenVisible(TestData.payment(1L, employee, "5000.00"));

            PaymentDetailResponse result = paymentService.review(payment.getId(),
                    new ReviewPaymentRequest(ReviewDecision.REJECT, "No invoice attached"), principal(financeManager));

            assertThat(result.status()).isEqualTo(PaymentStatus.REJECTED);
            assertThat(result.rejectionReason()).isEqualTo("No invoice attached");
        }

        @Test
        void paymentAwaitingApprovalCannotBeReviewedAgain() {
            PaymentRequest payment = givenVisible(TestData.payment(1L, employee, "5000.00"));
            payment.transitionTo(PaymentStatus.PENDING_APPROVAL);

            assertThatThrownBy(() -> paymentService.review(payment.getId(),
                    new ReviewPaymentRequest(ReviewDecision.REJECT, "Late rejection"), principal(financeManager)))
                    .isInstanceOf(ConflictException.class);
            assertThat(payment.getStatus()).isEqualTo(PaymentStatus.PENDING_APPROVAL);
        }
    }

    @Test
    void paymentTheUserCannotSeeIsNotFound() {
        when(paymentRepository.findOne(any(Specification.class))).thenReturn(Optional.empty());

        assertThatThrownBy(() -> paymentService.get(7L, principal(employee)))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Payment 7 not found");
    }

    private PaymentRequest givenVisible(PaymentRequest payment) {
        when(paymentRepository.findOne(any(Specification.class))).thenReturn(Optional.of(payment));
        return payment;
    }

    private static AuthenticatedUser principal(User user) {
        return new AuthenticatedUser(user.getId(), user.getEmail(), user.getRole());
    }
}
