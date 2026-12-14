package com.treasuryflow.risk.rules;

import com.treasuryflow.entity.BankAccount;
import com.treasuryflow.enums.PaymentStatus;
import com.treasuryflow.repository.PaymentRequestRepository;
import com.treasuryflow.risk.RiskContext;
import com.treasuryflow.risk.RiskOutcome;
import com.treasuryflow.risk.RiskRule;
import com.treasuryflow.util.BusinessCalendar;
import com.treasuryflow.util.UtcRange;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Map;

import static com.treasuryflow.util.Money.format;

/**
 * Today's active payments from the source account plus this one must stay within the
 * account's daily limit. "Today" is the business day (see {@link BusinessCalendar}).
 */
@Component
public class DailyLimitRule implements RiskRule {

    public static final String CODE = "DAILY_LIMIT";

    private final PaymentRequestRepository paymentRepository;
    private final BusinessCalendar calendar;

    public DailyLimitRule(PaymentRequestRepository paymentRepository, BusinessCalendar calendar) {
        this.paymentRepository = paymentRepository;
        this.calendar = calendar;
    }

    @Override
    public String code() {
        return CODE;
    }

    @Override
    public RiskOutcome evaluate(RiskContext context, Map<String, Object> params) {
        BankAccount account = context.sourceAccount();
        UtcRange today = calendar.day(calendar.dateOf(context.now()));
        BigDecimal spentToday = paymentRepository.sumAmountForAccountBetween(
                account.getId(), today.startInclusive(), today.endExclusive(), PaymentStatus.activeStatuses());

        BigDecimal totalWithThis = spentToday.add(context.amount());
        BigDecimal limit = account.getDailyLimit();
        if (totalWithThis.compareTo(limit) <= 0) {
            return RiskOutcome.pass("Today's total %s is within the daily limit %s"
                    .formatted(format(totalWithThis), format(limit)));
        }
        return RiskOutcome.fail("Today's total would be %s (already %s), above the daily limit %s"
                .formatted(format(totalWithThis), format(spentToday), format(limit)));
    }
}
