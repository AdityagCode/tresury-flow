package com.treasuryflow.risk.rules;

import com.treasuryflow.config.BusinessProperties;
import com.treasuryflow.entity.BankAccount;
import com.treasuryflow.enums.PaymentStatus;
import com.treasuryflow.repository.PaymentRequestRepository;
import com.treasuryflow.risk.RiskContext;
import com.treasuryflow.risk.RiskOutcome;
import com.treasuryflow.risk.RiskRule;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.Map;

import static com.treasuryflow.util.Money.format;

/**
 * Today's active payments from the source account plus this one must stay within the
 * account's daily limit. "Today" starts at midnight in the business time zone.
 */
@Component
public class DailyLimitRule implements RiskRule {

    public static final String CODE = "DAILY_LIMIT";

    private final PaymentRequestRepository paymentRepository;
    private final ZoneId businessZone;

    public DailyLimitRule(PaymentRequestRepository paymentRepository, BusinessProperties businessProperties) {
        this.paymentRepository = paymentRepository;
        this.businessZone = businessProperties.timeZone();
    }

    @Override
    public String code() {
        return CODE;
    }

    @Override
    public RiskOutcome evaluate(RiskContext context, Map<String, Object> params) {
        BankAccount account = context.sourceAccount();
        ZonedDateTime startOfDay = context.now().atZone(businessZone).toLocalDate().atStartOfDay(businessZone);
        BigDecimal spentToday = paymentRepository.sumAmountForAccountBetween(
                account.getId(),
                toUtc(startOfDay),
                toUtc(startOfDay.plusDays(1)),
                PaymentStatus.activeStatuses());

        BigDecimal totalWithThis = spentToday.add(context.amount());
        BigDecimal limit = account.getDailyLimit();
        if (totalWithThis.compareTo(limit) <= 0) {
            return RiskOutcome.pass("Today's total %s is within the daily limit %s"
                    .formatted(format(totalWithThis), format(limit)));
        }
        return RiskOutcome.fail("Today's total would be %s (already %s), above the daily limit %s"
                .formatted(format(totalWithThis), format(spentToday), format(limit)));
    }

    /** Payment timestamps are stored as UTC wall-clock times. */
    private static LocalDateTime toUtc(ZonedDateTime moment) {
        return moment.withZoneSameInstant(ZoneOffset.UTC).toLocalDateTime();
    }
}
