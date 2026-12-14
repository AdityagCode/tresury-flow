package com.treasuryflow.repository.specification;

import com.treasuryflow.dto.request.TransactionFilter;
import com.treasuryflow.entity.PaymentTransaction;
import com.treasuryflow.util.UtcRange;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;

public final class TransactionSpecifications {

    private TransactionSpecifications() {
    }

    /** Every filter that was given; absent filters are ignored. */
    public static Specification<PaymentTransaction> matching(TransactionFilter filter, UtcRange processed) {
        List<Specification<PaymentTransaction>> conditions = new ArrayList<>();
        if (filter.accountId() != null) {
            conditions.add((root, query, cb) -> cb.equal(root.get("account").get("id"), filter.accountId()));
        }
        if (filter.status() != null) {
            conditions.add((root, query, cb) -> cb.equal(root.get("status"), filter.status()));
        }
        RangeConditions.addRange(conditions, "processedAt", processed);
        return Specification.allOf(conditions);
    }
}
