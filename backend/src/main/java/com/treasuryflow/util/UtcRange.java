package com.treasuryflow.util;

import java.time.LocalDateTime;

/**
 * A time range in UTC wall-clock time, matching how timestamps are stored.
 * Either end may be null, meaning unbounded on that side.
 */
public record UtcRange(LocalDateTime startInclusive, LocalDateTime endExclusive) {

    public static final UtcRange UNBOUNDED = new UtcRange(null, null);
}
