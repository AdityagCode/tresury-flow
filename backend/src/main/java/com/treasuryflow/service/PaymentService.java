package com.treasuryflow.service;

import com.treasuryflow.dto.PaymentCreationResult;
import com.treasuryflow.dto.request.CreatePaymentRequest;
import com.treasuryflow.dto.request.PaymentFilter;
import com.treasuryflow.dto.request.ReviewPaymentRequest;
import com.treasuryflow.dto.response.PageResponse;
import com.treasuryflow.dto.response.PaymentDetailResponse;
import com.treasuryflow.dto.response.PaymentSummaryResponse;
import com.treasuryflow.security.AuthenticatedUser;
import org.springframework.data.domain.Pageable;

/** Creating, viewing, cancelling and reviewing payment requests. Approval is in {@link ApprovalService}. */
public interface PaymentService {

    /**
     * Creates a payment request in PENDING_REVIEW. Repeating the call with the same
     * Idempotency-Key and the same details returns the existing payment instead of a new one.
     */
    PaymentCreationResult create(CreatePaymentRequest request, String idempotencyKey, AuthenticatedUser requester);

    /** Payments this user may see, filtered and paged. */
    PageResponse<PaymentSummaryResponse> list(PaymentFilter filter, Pageable pageable, AuthenticatedUser viewer);

    PaymentDetailResponse get(Long paymentId, AuthenticatedUser viewer);

    /** The requester withdraws their own request while it is still awaiting review. */
    PaymentDetailResponse cancel(Long paymentId, AuthenticatedUser requester);

    /** A Finance Manager forwards the request for approval or rejects it. */
    PaymentDetailResponse review(Long paymentId, ReviewPaymentRequest request, AuthenticatedUser reviewer);
}
