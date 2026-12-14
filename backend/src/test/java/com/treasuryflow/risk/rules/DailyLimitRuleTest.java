package com.treasuryflow.risk.rules;

import com.treasuryflow.config.BusinessProperties;
import com.treasuryflow.enums.PaymentStatus;
import com.treasuryflow.repository.PaymentRequestRepository;
import com.treasuryflow.risk.RiskContext;
import com.treasuryflow.risk.RiskOutcome;
import com.treasuryflow.support.TestData;
import com.treasuryflow.util.BusinessCalendar;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DailyLimitRuleTest {

    // 20:00 UTC on 14 Dec is 01:30 IST on 15 Dec, so "today" is 15 Dec in India.
    private static final Instant NOW = Instant.parse("2026-12-14T20:00:00Z");
    private static final LocalDateTime IST_MIDNIGHT_IN_UTC = LocalDateTime.of(2026, 12, 14, 18, 30);

    @Mock
    private PaymentRequestRepository paymentRepository;

    private DailyLimitRule rule;

    @BeforeEach
    void setUp() {
        rule = new DailyLimitRule(paymentRepository,
                new BusinessCalendar(new BusinessProperties(ZoneId.of("Asia/Kolkata")), Clock.systemUTC()));
    }

    @Test
    void todayStartsAtMidnightInTheBusinessTimeZone() {
        givenSpentToday("0.00");

        evaluate("1.00");

        verify(paymentRepository).sumAmountForAccountBetween(eq(1L), eq(IST_MIDNIGHT_IN_UTC),
                eq(IST_MIDNIGHT_IN_UTC.plusDays(1)), eq(PaymentStatus.activeStatuses()));
    }

    @Test
    void passesUpToTheLimitExactly() {
        givenSpentToday("900000.00"); // daily limit is 10,00,000.00

        assertThat(evaluate("100000.00").passed()).isTrue();
    }

    @Test
    void failsWhenTodaysTotalWouldExceedTheLimit() {
        givenSpentToday("900000.00");

        RiskOutcome outcome = evaluate("100000.01");

        assertThat(outcome.passed()).isFalse();
        assertThat(outcome.message())
                .isEqualTo("Today's total would be 10,00,000.01 (already 9,00,000.00), above the daily limit 10,00,000.00");
    }

    private void givenSpentToday(String amount) {
        when(paymentRepository.sumAmountForAccountBetween(any(), any(), any(), any())).thenReturn(new BigDecimal(amount));
    }

    private RiskOutcome evaluate(String amount) {
        return rule.evaluate(new RiskContext(TestData.vendor(4L), TestData.account(1L), new BigDecimal(amount), NOW),
                Map.of());
    }
}
