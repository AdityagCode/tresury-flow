package com.treasuryflow.util;

import com.treasuryflow.config.BusinessProperties;
import com.treasuryflow.exception.InvalidRequestException;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BusinessCalendarTest {

    private static final LocalDate DEC_14 = LocalDate.of(2026, 12, 14);

    @Test
    void todayIsTheDateInIndiaNotInUtc() {
        // 20:00 UTC on 14 Dec is 01:30 on 15 Dec in India.
        assertThat(calendarAt("2026-12-14T20:00:00Z").today()).isEqualTo(LocalDate.of(2026, 12, 15));
        assertThat(calendarAt("2026-12-14T18:29:59Z").today()).isEqualTo(DEC_14);
    }

    @Test
    void aBusinessDayStartsAtIndianMidnightExpressedInUtc() {
        UtcRange day = calendarAt("2026-12-14T10:00:00Z").day(DEC_14);

        assertThat(day.startInclusive()).isEqualTo(LocalDateTime.of(2026, 12, 13, 18, 30));
        assertThat(day.endExclusive()).isEqualTo(LocalDateTime.of(2026, 12, 14, 18, 30));
    }

    @Test
    void betweenIncludesBothEndDates() {
        UtcRange range = calendarAt("2026-12-14T10:00:00Z").between(LocalDate.of(2026, 12, 1), DEC_14);

        assertThat(range.startInclusive()).isEqualTo(LocalDateTime.of(2026, 11, 30, 18, 30));
        assertThat(range.endExclusive()).isEqualTo(LocalDateTime.of(2026, 12, 14, 18, 30));
    }

    @Test
    void missingEndsAreLeftOpen() {
        BusinessCalendar calendar = calendarAt("2026-12-14T10:00:00Z");

        assertThat(calendar.between(null, null)).isEqualTo(UtcRange.UNBOUNDED);
        assertThat(calendar.between(DEC_14, null).endExclusive()).isNull();
        assertThat(calendar.between(null, DEC_14).startInclusive()).isNull();
    }

    @Test
    void fromAfterToIsRefused() {
        assertThatThrownBy(() -> calendarAt("2026-12-14T10:00:00Z").between(DEC_14, DEC_14.minusDays(1)))
                .isInstanceOf(InvalidRequestException.class);
    }

    private static BusinessCalendar calendarAt(String instant) {
        return new BusinessCalendar(new BusinessProperties(ZoneId.of("Asia/Kolkata")),
                Clock.fixed(Instant.parse(instant), ZoneOffset.UTC));
    }
}
