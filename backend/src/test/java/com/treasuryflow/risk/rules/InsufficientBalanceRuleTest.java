package com.treasuryflow.risk.rules;

import com.treasuryflow.entity.BankAccount;
import com.treasuryflow.risk.RiskContext;
import com.treasuryflow.risk.RiskOutcome;
import com.treasuryflow.support.TestData;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class InsufficientBalanceRuleTest {

    private final InsufficientBalanceRule rule = new InsufficientBalanceRule();
    private final BankAccount account = TestData.account(1L); // balance 25,00,000.00

    @Test
    void passesWhenTheAvailableBalanceCoversTheAmount() {
        assertThat(evaluate("2500000.00").passed()).isTrue();
    }

    @Test
    void failsWhenTheAmountIsAboveTheBalance() {
        RiskOutcome outcome = evaluate("2500000.01");

        assertThat(outcome.passed()).isFalse();
        assertThat(outcome.message()).isEqualTo("Available balance 25,00,000.00 in Account 1 is less than 25,00,000.01");
    }

    @Test
    void reservedFundsAreNotAvailable() {
        ReflectionTestUtils.setField(account, "reservedAmount", new BigDecimal("2000000.00"));

        assertThat(evaluate("600000.00").passed()).isFalse();
        assertThat(evaluate("500000.00").passed()).isTrue();
    }

    private RiskOutcome evaluate(String amount) {
        return rule.evaluate(new RiskContext(TestData.vendor(4L), account, new BigDecimal(amount), Instant.now()), Map.of());
    }
}
