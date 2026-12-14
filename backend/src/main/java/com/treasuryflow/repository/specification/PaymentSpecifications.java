package com.treasuryflow.repository.specification;

import com.treasuryflow.dto.request.PaymentFilter;
import com.treasuryflow.entity.PaymentRequest;
import com.treasuryflow.entity.PaymentStatusHistory;
import com.treasuryflow.enums.PaymentStatus;
import com.treasuryflow.security.AuthenticatedUser;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Query conditions for payments. {@link #visibleTo} is the one place that decides which
 * payments each role may see; every read and every action goes through it, so a payment
 * a user may not see answers 404 rather than revealing that it exists.
 */
public final class PaymentSpecifications {

    private static final String ID = "id";
    private static final String STATUS = "status";
    private static final String CREATED_AT = "createdAt";

    private PaymentSpecifications() {
    }

    /**
     * Admin and Finance Manager: every payment.
     * Employee: only payments they created.
     * Approver: payments awaiting approval, plus any payment they have acted on.
     */
    public static Specification<PaymentRequest> visibleTo(AuthenticatedUser user) {
        return switch (user.role()) {
            case ADMIN, FINANCE_MANAGER -> (root, query, cb) -> cb.conjunction();
            case EMPLOYEE -> (root, query, cb) -> cb.equal(root.get("createdBy").get(ID), user.id());
            case APPROVER -> (root, query, cb) -> {
                Subquery<Long> actedOn = query.subquery(Long.class);
                Root<PaymentStatusHistory> history = actedOn.from(PaymentStatusHistory.class);
                actedOn.select(history.get("payment").get(ID))
                        .where(cb.equal(history.get("changedBy").get(ID), user.id()));
                return cb.or(
                        cb.equal(root.get(STATUS), PaymentStatus.PENDING_APPROVAL),
                        root.get(ID).in(actedOn));
            };
        };
    }

    public static Specification<PaymentRequest> hasId(Long id) {
        return (root, query, cb) -> cb.equal(root.get(ID), id);
    }

    /** Visibility plus every filter that was given; absent filters are ignored. */
    public static Specification<PaymentRequest> matching(PaymentFilter filter, AuthenticatedUser user) {
        List<Specification<PaymentRequest>> conditions = new ArrayList<>();
        conditions.add(visibleTo(user));
        if (filter.status() != null) {
            conditions.add((root, query, cb) -> cb.equal(root.get(STATUS), filter.status()));
        }
        if (filter.vendorId() != null) {
            conditions.add((root, query, cb) -> cb.equal(root.get("vendor").get(ID), filter.vendorId()));
        }
        if (filter.from() != null) {
            LocalDate from = filter.from();
            conditions.add((root, query, cb) -> cb.greaterThanOrEqualTo(root.get(CREATED_AT), from.atStartOfDay()));
        }
        if (filter.to() != null) {
            LocalDate dayAfterTo = filter.to().plusDays(1);
            conditions.add((root, query, cb) -> cb.lessThan(root.get(CREATED_AT), dayAfterTo.atStartOfDay()));
        }
        return Specification.allOf(conditions);
    }
}
