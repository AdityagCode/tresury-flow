package com.treasuryflow.risk.rules;

import com.treasuryflow.entity.Vendor;
import com.treasuryflow.risk.RiskContext;
import com.treasuryflow.risk.RiskOutcome;
import com.treasuryflow.support.TestData;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class BlocklistRuleTest {

    private final BlocklistRule rule = new BlocklistRule();

    @Test
    void passesForANormalVendor() {
        assertThat(evaluate(TestData.vendor(4L)).passed()).isTrue();
    }

    @Test
    void failsForABlocklistedVendor() {
        Vendor vendor = TestData.vendor(5L);
        vendor.setBlocklisted(true);

        RiskOutcome outcome = evaluate(vendor);

        assertThat(outcome.passed()).isFalse();
        assertThat(outcome.message()).isEqualTo("Vendor Vendor 5 is blocklisted");
    }

    private RiskOutcome evaluate(Vendor vendor) {
        return rule.evaluate(new RiskContext(vendor, TestData.account(1L), BigDecimal.TEN, Instant.now()), Map.of());
    }
}
