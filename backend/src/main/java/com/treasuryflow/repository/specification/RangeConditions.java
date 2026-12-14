package com.treasuryflow.repository.specification;

import com.treasuryflow.util.UtcRange;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDateTime;
import java.util.List;

/** Adds the bounds of a {@link UtcRange} on a timestamp attribute to a list of conditions. */
final class RangeConditions {

    private RangeConditions() {
    }

    static <T> void addRange(List<Specification<T>> conditions, String attribute, UtcRange range) {
        if (range.startInclusive() != null) {
            LocalDateTime start = range.startInclusive();
            conditions.add((root, query, cb) -> cb.greaterThanOrEqualTo(root.get(attribute), start));
        }
        if (range.endExclusive() != null) {
            LocalDateTime end = range.endExclusive();
            conditions.add((root, query, cb) -> cb.lessThan(root.get(attribute), end));
        }
    }
}
