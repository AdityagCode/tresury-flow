package com.treasuryflow.service.impl;

import com.treasuryflow.dto.AuditEvent;
import com.treasuryflow.dto.PaymentCreationResult;
import com.treasuryflow.dto.request.CreatePaymentRequest;
import com.treasuryflow.dto.request.PaymentFilter;
import com.treasuryflow.dto.request.ReviewPaymentRequest;
import com.treasuryflow.dto.response.PageResponse;
import com.treasuryflow.dto.response.PaymentDetailResponse;
import com.treasuryflow.dto.response.PaymentSummaryResponse;
import com.treasuryflow.entity.BankAccount;
import com.treasuryflow.entity.PaymentRequest;
import com.treasuryflow.entity.User;
import com.treasuryflow.entity.Vendor;
import com.treasuryflow.enums.AuditAction;
import com.treasuryflow.enums.PaymentStatus;
import com.treasuryflow.enums.ReviewDecision;
import com.treasuryflow.exception.ForbiddenOperationException;
import com.treasuryflow.exception.IdempotencyKeyReusedException;
import com.treasuryflow.exception.InvalidRequestException;
import com.treasuryflow.mapper.PaymentMapper;
import com.treasuryflow.repository.BankAccountRepository;
import com.treasuryflow.repository.PaymentRequestRepository;
import com.treasuryflow.repository.VendorRepository;
import com.treasuryflow.repository.specification.PaymentSpecifications;
import com.treasuryflow.security.AuthenticatedUser;
import com.treasuryflow.service.AuditService;
import com.treasuryflow.service.PaymentService;
import com.treasuryflow.statemachine.PaymentStateMachine;
import com.treasuryflow.util.ReferenceNumbers;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class PaymentServiceImpl implements PaymentService {

    private static final Pattern IDEMPOTENCY_KEY_FORMAT = Pattern.compile("[A-Za-z0-9_-]{8,64}");
    private static final String FORWARDED_REMARKS = "Forwarded for approval";
    private static final String CANCELLED_REMARKS = "Cancelled by requester";

    private final PaymentRequestRepository paymentRepository;
    private final VendorRepository vendorRepository;
    private final BankAccountRepository bankAccountRepository;
    private final PaymentStateMachine stateMachine;
    private final PaymentLookup lookup;
    private final PaymentMapper paymentMapper;
    private final AuditService auditService;
    private final Clock clock;

    @Override
    @Transactional
    public PaymentCreationResult create(CreatePaymentRequest request, String idempotencyKey,
                                        AuthenticatedUser requester) {
        validateIdempotencyKey(idempotencyKey);
        Optional<PaymentRequest> earlier =
                paymentRepository.findByCreatedByIdAndIdempotencyKey(requester.id(), idempotencyKey);
        if (earlier.isPresent()) {
            return replay(earlier.get(), request);
        }

        User creator = lookup.loadActor(requester);
        Vendor vendor = findVendor(request.vendorId());
        BankAccount sourceAccount = findActiveAccount(request.sourceAccountId());

        PaymentRequest payment = paymentRepository.save(PaymentRequest.create(
                vendor, sourceAccount, request.amount(), request.purpose().trim(), creator, idempotencyKey));
        payment.assignReferenceNo(ReferenceNumbers.payment(LocalDate.now(clock).getYear(), payment.getId()));
        stateMachine.recordCreation(payment, creator);

        auditService.record(AuditEvent.forPayment(AuditAction.PAYMENT_CREATED, creator.getId(), payment.getId(),
                Map.of("referenceNo", payment.getReferenceNo(),
                        "amount", payment.getAmount(),
                        "vendorId", vendor.getId())));
        return new PaymentCreationResult(lookup.toDetail(payment), true);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<PaymentSummaryResponse> list(PaymentFilter filter, Pageable pageable,
                                                     AuthenticatedUser viewer) {
        return PageResponse.from(
                paymentRepository.findAll(PaymentSpecifications.matching(filter, viewer), pageable),
                paymentMapper::toSummary);
    }

    @Override
    @Transactional(readOnly = true)
    public PaymentDetailResponse get(Long paymentId, AuthenticatedUser viewer) {
        return lookup.toDetail(lookup.findVisible(paymentId, viewer));
    }

    @Override
    @Transactional
    public PaymentDetailResponse cancel(Long paymentId, AuthenticatedUser requester) {
        PaymentRequest payment = lookup.findVisible(paymentId, requester);
        if (!payment.isCreatedBy(requester.id())) {
            throw new ForbiddenOperationException("Only the person who created a request can cancel it");
        }
        lookup.requireStatus(payment, PaymentStatus.PENDING_REVIEW, "Only requests awaiting review can be cancelled");

        User actor = lookup.loadActor(requester);
        stateMachine.transition(payment, PaymentStatus.CANCELLED, actor, CANCELLED_REMARKS);
        auditService.record(AuditEvent.forPayment(AuditAction.PAYMENT_CANCELLED, actor.getId(), payment.getId(), null));
        return lookup.toDetail(payment);
    }

    @Override
    @Transactional
    public PaymentDetailResponse review(Long paymentId, ReviewPaymentRequest request, AuthenticatedUser reviewer) {
        PaymentRequest payment = lookup.findVisible(paymentId, reviewer);
        lookup.requireStatus(payment, PaymentStatus.PENDING_REVIEW, "Payment is not awaiting review");
        User actor = lookup.loadActor(reviewer);
        payment.recordReviewer(actor);

        if (request.decision() == ReviewDecision.FORWARD) {
            forward(payment, actor, request.remarks());
        } else {
            rejectAtReview(payment, actor, request.remarks());
        }
        return lookup.toDetail(payment);
    }

    private void forward(PaymentRequest payment, User reviewer, String remarks) {
        String note = isBlank(remarks) ? FORWARDED_REMARKS : remarks.trim();
        stateMachine.transition(payment, PaymentStatus.PENDING_APPROVAL, reviewer, note);
        auditService.record(AuditEvent.forPayment(AuditAction.PAYMENT_FORWARDED, reviewer.getId(), payment.getId(), null));
    }

    private void rejectAtReview(PaymentRequest payment, User reviewer, String remarks) {
        if (isBlank(remarks)) {
            throw new InvalidRequestException("Remarks are required when rejecting a payment");
        }
        String reason = remarks.trim();
        payment.recordRejectionReason(reason);
        stateMachine.transition(payment, PaymentStatus.REJECTED, reviewer, reason);
        auditService.record(AuditEvent.forPayment(AuditAction.PAYMENT_REJECTED, reviewer.getId(), payment.getId(),
                Map.of("stage", "REVIEW", "reason", reason)));
    }

    /**
     * A retried create: return the payment the key already produced, but only if the details
     * match. The same key with different details is a client bug, not a retry.
     */
    private PaymentCreationResult replay(PaymentRequest earlier, CreatePaymentRequest request) {
        boolean sameRequest = earlier.hasSameDetails(
                request.vendorId(), request.sourceAccountId(), request.amount(), request.purpose().trim());
        if (!sameRequest) {
            throw new IdempotencyKeyReusedException();
        }
        return new PaymentCreationResult(lookup.toDetail(earlier), false);
    }

    private Vendor findVendor(Long vendorId) {
        return vendorRepository.findById(vendorId)
                .orElseThrow(() -> new InvalidRequestException("Vendor " + vendorId + " does not exist"));
    }

    private BankAccount findActiveAccount(Long accountId) {
        return bankAccountRepository.findById(accountId)
                .filter(BankAccount::isActive)
                .orElseThrow(() -> new InvalidRequestException(
                        "Source account " + accountId + " does not exist or is inactive"));
    }

    private static void validateIdempotencyKey(String key) {
        if (key == null || !IDEMPOTENCY_KEY_FORMAT.matcher(key).matches()) {
            throw new InvalidRequestException(
                    "Idempotency-Key must be 8 to 64 letters, digits, '-' or '_' (a UUID works)");
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
