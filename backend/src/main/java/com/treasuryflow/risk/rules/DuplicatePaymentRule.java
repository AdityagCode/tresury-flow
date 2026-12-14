package com.treasuryflow.risk.rules;

import com.treasuryflow.enums.PaymentStatus;
import com.treasuryflow.exception.InvalidRequestException;
import com.treasuryflow.repository.PaymentRequestRepository;
import com.treasuryflow.risk.RiskContext;
import com.treasuryflow.risk.RiskOutcome;
import com.treasuryflow.risk.RiskRule;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static com.treasuryflow.util.Money.format;

/**
 * Catches likely double payments: another active payment to the same vendor for the same
 * amount within {@code windowHours}. Different from the Idempotency-Key, which catches the
 * same request sent twice; this catches two separate requests for the same bill.
 */
@Component
public class DuplicatePaymentRule implements RiskRule {

    public static final String CODE = "DUPLICATE";
    static final String WINDOW_HOURS = "windowHours";
    static final int DEFAULT_WINDOW_HOURS = 24;
    private static final int MAX_WINDOW_HOURS = 24 * 30;

    private final PaymentRequestRepository paymentRepository;

    public DuplicatePaymentRule(PaymentRequestRepository paymentRepository) {
        this.paymentRepository = paymentRepository;
    }

    @Override
    public String code() {
        return CODE;
    }

    @Override
    public RiskOutcome evaluate(RiskContext context, Map<String, Object> params) {
        int windowHours = windowHours(params);
        LocalDateTime since = LocalDateTime.ofInstant(
                context.now().minus(Duration.ofHours(windowHours)), ZoneOffset.UTC);
        boolean duplicateFound = paymentRepository.existsSimilarSince(
                context.vendor().getId(), context.amount(), since, PaymentStatus.activeStatuses());

        if (duplicateFound) {
            return RiskOutcome.fail("Another payment of %s to %s was raised in the last %d hours"
                    .formatted(format(context.amount()), context.vendor().getName(), windowHours));
        }
        return RiskOutcome.pass("No similar payment in the last %d hours".formatted(windowHours));
    }

    @Override
    public void validateParams(Map<String, Object> params) {
        Map<String, Object> given = params == null ? Map.of() : params;
        Set<String> unknown = new HashSet<>(given.keySet());
        unknown.remove(WINDOW_HOURS);
        if (!unknown.isEmpty()) {
            throw new InvalidRequestException("Unknown parameters for " + CODE + ": " + unknown);
        }
        Object value = given.get(WINDOW_HOURS);
        boolean wholeNumber = value instanceof Integer || value instanceof Long;
        if (!wholeNumber || ((Number) value).longValue() < 1 || ((Number) value).longValue() > MAX_WINDOW_HOURS) {
            throw new InvalidRequestException(
                    WINDOW_HOURS + " must be a whole number of hours from 1 to " + MAX_WINDOW_HOURS);
        }
    }

    private static int windowHours(Map<String, Object> params) {
        Object value = params.get(WINDOW_HOURS);
        return value instanceof Number number ? number.intValue() : DEFAULT_WINDOW_HOURS;
    }
}
