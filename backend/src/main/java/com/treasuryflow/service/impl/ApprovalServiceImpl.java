package com.treasuryflow.service.impl;

import com.treasuryflow.dto.AuditEvent;
import com.treasuryflow.dto.request.ApprovePaymentRequest;
import com.treasuryflow.dto.request.RejectPaymentRequest;
import com.treasuryflow.dto.response.PaymentDetailResponse;
import com.treasuryflow.entity.PaymentRequest;
import com.treasuryflow.entity.User;
import com.treasuryflow.enums.AuditAction;
import com.treasuryflow.enums.PaymentStatus;
import com.treasuryflow.event.PaymentApprovedEvent;
import com.treasuryflow.exception.ForbiddenOperationException;
import com.treasuryflow.security.AuthenticatedUser;
import com.treasuryflow.service.ApprovalService;
import com.treasuryflow.service.AuditService;
import com.treasuryflow.statemachine.PaymentStateMachine;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class ApprovalServiceImpl implements ApprovalService {

    private static final String NOT_AWAITING_APPROVAL = "Payment is not awaiting approval";
    private static final String APPROVED_REMARKS = "Approved";

    private final PaymentStateMachine stateMachine;
    private final PaymentLookup lookup;
    private final AuditService auditService;
    private final ApplicationEventPublisher events;

    @Override
    @Transactional
    public PaymentDetailResponse approve(Long paymentId, ApprovePaymentRequest request, AuthenticatedUser approver) {
        PaymentRequest payment = lookup.findVisible(paymentId, approver);
        lookup.requireStatus(payment, PaymentStatus.PENDING_APPROVAL, NOT_AWAITING_APPROVAL);
        User actor = lookup.loadActor(approver);
        ensureNotInvolved(payment, actor);
        ensureWithinApprovalLimit(payment, actor);

        // Throws if the balance no longer covers it; the whole approval then rolls back.
        payment.getSourceAccount().reserve(payment.getAmount());
        payment.recordApprover(actor);
        String remarks = request.remarks() == null || request.remarks().isBlank()
                ? APPROVED_REMARKS
                : request.remarks().trim();
        stateMachine.transition(payment, PaymentStatus.APPROVED, actor, remarks);
        auditService.record(AuditEvent.forPayment(AuditAction.PAYMENT_APPROVED, actor.getId(), payment.getId(),
                Map.of("amount", payment.getAmount(), "approvalLimit", actor.getApprovalLimit())));
        events.publishEvent(new PaymentApprovedEvent(payment.getId()));
        return lookup.toDetail(payment);
    }

    @Override
    @Transactional
    public PaymentDetailResponse reject(Long paymentId, RejectPaymentRequest request, AuthenticatedUser approver) {
        PaymentRequest payment = lookup.findVisible(paymentId, approver);
        lookup.requireStatus(payment, PaymentStatus.PENDING_APPROVAL, NOT_AWAITING_APPROVAL);
        User actor = lookup.loadActor(approver);
        ensureNotInvolved(payment, actor);

        String reason = request.reason().trim();
        payment.recordRejectionReason(reason);
        stateMachine.transition(payment, PaymentStatus.REJECTED, actor, reason);
        auditService.record(AuditEvent.forPayment(AuditAction.PAYMENT_REJECTED, actor.getId(), payment.getId(),
                Map.of("stage", "APPROVAL", "reason", reason)));
        return lookup.toDetail(payment);
    }

    /** Segregation of duties: whoever created or reviewed a request may not decide on it. */
    private static void ensureNotInvolved(PaymentRequest payment, User approver) {
        if (payment.isCreatedBy(approver.getId())) {
            throw new ForbiddenOperationException("You cannot approve or reject your own request");
        }
        if (payment.isReviewedBy(approver.getId())) {
            throw new ForbiddenOperationException("You reviewed this request, so another approver must decide on it");
        }
    }

    private static void ensureWithinApprovalLimit(PaymentRequest payment, User approver) {
        BigDecimal limit = approver.getApprovalLimit();
        if (limit == null) {
            throw new ForbiddenOperationException("You have no approval limit set");
        }
        if (payment.getAmount().compareTo(limit) > 0) {
            throw new ForbiddenOperationException("Amount %s exceeds your approval limit of %s"
                    .formatted(payment.getAmount().toPlainString(), limit.toPlainString()));
        }
    }
}
