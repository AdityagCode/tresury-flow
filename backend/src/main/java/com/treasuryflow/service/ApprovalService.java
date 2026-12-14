package com.treasuryflow.service;

import com.treasuryflow.dto.request.ApprovePaymentRequest;
import com.treasuryflow.dto.request.RejectPaymentRequest;
import com.treasuryflow.dto.response.PaymentDetailResponse;
import com.treasuryflow.security.AuthenticatedUser;

/**
 * The approval step. Besides the APPROVER role, it enforces two rules that roles alone
 * cannot express: segregation of duties (nobody decides on a request they created or
 * reviewed) and the approver's authority limit.
 */
public interface ApprovalService {

    PaymentDetailResponse approve(Long paymentId, ApprovePaymentRequest request, AuthenticatedUser approver);

    PaymentDetailResponse reject(Long paymentId, RejectPaymentRequest request, AuthenticatedUser approver);
}
