package com.treasuryflow.util;

import com.treasuryflow.config.BusinessProperties;
import com.treasuryflow.exception.InvalidRequestException;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;

/**
 * Turns business dates into stored timestamps. Timestamps are stored in UTC, but a business day
 * runs from midnight to midnight in the business time zone (India by default), so "today" or
 * "from 14 Dec" must be converted before querying.
 */
@Component
public class BusinessCalendar {

    private final ZoneId zone;
    private final Clock clock;

    public BusinessCalendar(BusinessProperties properties, Clock clock) {
        this.zone = properties.timeZone();
        this.clock = clock;
    }

    public LocalDate today() {
        return dateOf(clock.instant());
    }

    public LocalDate dateOf(Instant instant) {
        return instant.atZone(zone).toLocalDate();
    }

    /** The whole of one business day. */
    public UtcRange day(LocalDate date) {
        return new UtcRange(startOf(date), startOf(date.plusDays(1)));
    }

    /**
     * From the start of {@code from} to the end of {@code to}, both inclusive; either may be null.
     *
     * @throws InvalidRequestException if {@code from} is after {@code to}
     */
    public UtcRange between(LocalDate from, LocalDate to) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new InvalidRequestException("'from' must not be after 'to'");
        }
        return new UtcRange(
                from == null ? null : startOf(from),
                to == null ? null : startOf(to.plusDays(1)));
    }

    private LocalDateTime startOf(LocalDate date) {
        return date.atStartOfDay(zone).withZoneSameInstant(ZoneOffset.UTC).toLocalDateTime();
    }
}
