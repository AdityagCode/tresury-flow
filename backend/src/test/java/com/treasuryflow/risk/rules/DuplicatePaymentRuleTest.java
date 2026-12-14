package com.treasuryflow.risk.rules;

import com.treasuryflow.enums.PaymentStatus;
import com.treasuryflow.exception.InvalidRequestException;
import com.treasuryflow.repository.PaymentRequestRepository;
import com.treasuryflow.risk.RiskContext;
import com.treasuryflow.risk.RiskOutcome;
import com.treasuryflow.support.TestData;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DuplicatePaymentRuleTest {

    private static final Instant NOW = Instant.parse("2026-12-14T10:00:00Z");
    private static final BigDecimal AMOUNT = new BigDecimal("200000.00");

    @Mock
    private PaymentRequestRepository paymentRepository;

    @InjectMocks
    private DuplicatePaymentRule rule;

    @Test
    void passesWhenNoSimilarPaymentExists() {
        when(paymentRepository.existsSimilarSince(any(), any(), any(), any())).thenReturn(false);

        assertThat(evaluate(Map.of("windowHours", 24)).passed()).isTrue();
    }

    @Test
    void failsWhenTheSameVendorAndAmountWasRaisedRecently() {
        when(paymentRepository.existsSimilarSince(any(), any(), any(), any())).thenReturn(true);

        RiskOutcome outcome = evaluate(Map.of("windowHours", 24));

        assertThat(outcome.passed()).isFalse();
        assertThat(outcome.message()).isEqualTo("Another payment of 2,00,000.00 to Vendor 4 was raised in the last 24 hours");
    }

    @Test
    void looksBackOverTheConfiguredWindowAtActivePaymentsOnly() {
        evaluate(Map.of("windowHours", 6));

        verify(paymentRepository).existsSimilarSince(eq(4L), eq(AMOUNT),
                eq(LocalDateTime.of(2026, 12, 14, 4, 0)), eq(PaymentStatus.activeStatuses()));
    }

    @Test
    void defaultsToTwentyFourHoursWithoutParameters() {
        evaluate(Map.of());

        verify(paymentRepository).existsSimilarSince(any(), any(),
                eq(LocalDateTime.of(2026, 12, 13, 10, 0)), any());
    }

    @Test
    void acceptsAWholeNumberOfHoursInRange() {
        assertThatNoException().isThrownBy(() -> rule.validateParams(Map.of("windowHours", 48)));
    }

    @Test
    void rejectsBadParameters() {
        assertThatThrownBy(() -> rule.validateParams(Map.of("windowHours", 0))).isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> rule.validateParams(Map.of("windowHours", 721))).isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> rule.validateParams(Map.of("windowHours", 1.5))).isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> rule.validateParams(Map.of("windowHours", "24"))).isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> rule.validateParams(Map.of())).isInstanceOf(InvalidRequestException.class);
        Map<String, Object> extra = new HashMap<>(Map.of("windowHours", 24, "minAmount", 5));
        assertThatThrownBy(() -> rule.validateParams(extra)).isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("minAmount");
    }

    private RiskOutcome evaluate(Map<String, Object> params) {
        return rule.evaluate(new RiskContext(TestData.vendor(4L), TestData.account(1L), AMOUNT, NOW), params);
    }
}
