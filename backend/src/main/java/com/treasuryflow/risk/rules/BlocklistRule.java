package com.treasuryflow.risk.rules;

import com.treasuryflow.risk.RiskContext;
import com.treasuryflow.risk.RiskOutcome;
import com.treasuryflow.risk.RiskRule;
import org.springframework.stereotype.Component;

import java.util.Map;

/** The vendor must not be on the blocklist. */
@Component
public class BlocklistRule implements RiskRule {

    public static final String CODE = "BLOCKLIST";

    @Override
    public String code() {
        return CODE;
    }

    @Override
    public RiskOutcome evaluate(RiskContext context, Map<String, Object> params) {
        if (context.vendor().isBlocklisted()) {
            return RiskOutcome.fail("Vendor %s is blocklisted".formatted(context.vendor().getName()));
        }
        return RiskOutcome.pass("Vendor is not blocklisted");
    }
}
