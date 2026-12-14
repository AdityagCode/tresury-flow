package com.treasuryflow.repository.specification;

import com.treasuryflow.dto.request.AuditLogFilter;
import com.treasuryflow.entity.AuditLog;
import com.treasuryflow.util.UtcRange;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;

public final class AuditLogSpecifications {

    private AuditLogSpecifications() {
    }

    /** Every filter that was given; absent filters are ignored. */
    public static Specification<AuditLog> matching(AuditLogFilter filter, UtcRange created) {
        List<Specification<AuditLog>> conditions = new ArrayList<>();
        addEqual(conditions, "userId", filter.userId());
        addEqual(conditions, "action", filter.action() == null ? null : filter.action().name());
        addEqual(conditions, "entityType", filter.entityType());
        addEqual(conditions, "entityId", filter.entityId());
        RangeConditions.addRange(conditions, "createdAt", created);
        return Specification.allOf(conditions);
    }

    private static void addEqual(List<Specification<AuditLog>> conditions, String attribute, Object value) {
        if (value != null) {
            conditions.add((root, query, cb) -> cb.equal(root.get(attribute), value));
        }
    }
}
