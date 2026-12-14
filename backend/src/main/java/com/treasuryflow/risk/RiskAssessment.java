package com.treasuryflow.risk;

import com.treasuryflow.entity.PaymentRequest;
import com.treasuryflow.entity.RiskCheckResult;

import java.util.List;

/** All checks run for one proposed payment. */
public record RiskAssessment(List<RiskCheck> checks) {

    public RiskAssessment {
        checks = List.copyOf(checks);
    }

    public boolean isBlocked() {
        return checks.stream().anyMatch(RiskCheck::blocks);
    }

    public List<RiskCheck> blockingFailures() {
        return checks.stream().filter(RiskCheck::blocks).toList();
    }

    public List<RiskCheckResult> toResults(PaymentRequest payment) {
        return checks.stream()
                .map(check -> RiskCheckResult.of(payment, check.ruleCode(), check.action(),
                        check.passed(), check.message()))
                .toList();
    }
}
