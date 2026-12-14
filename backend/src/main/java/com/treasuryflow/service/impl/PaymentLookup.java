package com.treasuryflow.service.impl;

import com.treasuryflow.dto.response.PaymentDetailResponse;
import com.treasuryflow.entity.PaymentRequest;
import com.treasuryflow.entity.User;
import com.treasuryflow.enums.PaymentStatus;
import com.treasuryflow.exception.ConflictException;
import com.treasuryflow.exception.ForbiddenOperationException;
import com.treasuryflow.exception.ResourceNotFoundException;
import com.treasuryflow.mapper.PaymentMapper;
import com.treasuryflow.repository.PaymentRequestRepository;
import com.treasuryflow.repository.PaymentStatusHistoryRepository;
import com.treasuryflow.repository.PaymentTransactionRepository;
import com.treasuryflow.repository.RiskCheckResultRepository;
import com.treasuryflow.repository.UserRepository;
import com.treasuryflow.security.AuthenticatedUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import static com.treasuryflow.repository.specification.PaymentSpecifications.hasId;
import static com.treasuryflow.repository.specification.PaymentSpecifications.visibleTo;

/** Steps shared by the payment and approval services. Callers provide the transaction. */
@Component
@RequiredArgsConstructor
class PaymentLookup {

    private static final String PAYMENT = "Payment";
    private static final String USER = "User";

    private final PaymentRequestRepository paymentRepository;
    private final PaymentStatusHistoryRepository historyRepository;
    private final RiskCheckResultRepository riskResultRepository;
    private final PaymentTransactionRepository transactionRepository;
    private final UserRepository userRepository;
    private final PaymentMapper paymentMapper;

    /** The payment, if this user may see it; otherwise 404, so its existence is not revealed. */
    PaymentRequest findVisible(Long paymentId, AuthenticatedUser user) {
        return paymentRepository.findOne(visibleTo(user).and(hasId(paymentId)))
                .orElseThrow(() -> new ResourceNotFoundException(PAYMENT, paymentId));
    }

    /**
     * The acting user, freshly loaded: the access token may be up to 15 minutes old,
     * and decisions such as approval limits must use current data.
     */
    User loadActor(AuthenticatedUser user) {
        User actor = userRepository.findById(user.id())
                .orElseThrow(() -> new ResourceNotFoundException(USER, user.id()));
        if (!actor.isActive()) {
            throw new ForbiddenOperationException("Your account is disabled");
        }
        return actor;
    }

    void requireStatus(PaymentRequest payment, PaymentStatus expected, String message) {
        if (payment.getStatus() != expected) {
            throw new ConflictException(message + " (current status: " + payment.getStatus() + ")");
        }
    }

    PaymentDetailResponse toDetail(PaymentRequest payment) {
        return paymentMapper.toDetail(payment,
                riskResultRepository.findByPaymentIdOrderByIdAsc(payment.getId()),
                transactionRepository.findByPaymentIdOrderByProcessedAtAsc(payment.getId()),
                historyRepository.findByPaymentIdOrderByChangedAtAscIdAsc(payment.getId()));
    }
}
