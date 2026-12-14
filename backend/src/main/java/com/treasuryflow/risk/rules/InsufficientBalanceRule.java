package com.treasuryflow.risk.rules;

import com.treasuryflow.entity.BankAccount;
import com.treasuryflow.risk.RiskContext;
import com.treasuryflow.risk.RiskOutcome;
import com.treasuryflow.risk.RiskRule;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Map;

import static com.treasuryflow.util.Money.format;

/**
 * The source account must have enough available balance: its balance minus funds already
 * reserved for approved payments. The balance is checked again when funds are reserved.
 */
@Component
public class InsufficientBalanceRule implements RiskRule {

    public static final String CODE = "INSUFFICIENT_BALANCE";

    @Override
    public String code() {
        return CODE;
    }

    @Override
    public RiskOutcome evaluate(RiskContext context, Map<String, Object> params) {
        BankAccount account = context.sourceAccount();
        BigDecimal available = account.getAvailableBalance();
        if (available.compareTo(context.amount()) >= 0) {
            return RiskOutcome.pass("Available balance %s covers the amount".formatted(format(available)));
        }
        return RiskOutcome.fail("Available balance %s in %s is less than %s".formatted(
                format(available), account.getAccountName(), format(context.amount())));
    }
}
