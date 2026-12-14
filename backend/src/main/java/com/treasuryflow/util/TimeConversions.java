package com.treasuryflow.util;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

/** The database stores UTC wall-clock times; the API exposes them as instants ("...Z"). */
public final class TimeConversions {

    private TimeConversions() {
    }

    public static Instant toInstant(LocalDateTime utcDateTime) {
        return utcDateTime == null ? null : utcDateTime.toInstant(ZoneOffset.UTC);
    }
}
