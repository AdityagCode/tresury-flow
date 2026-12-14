package com.treasuryflow.exception;

import com.treasuryflow.risk.RiskCheck;
import org.springframework.http.HttpStatus;

import java.util.List;

/** A payment was refused because one or more BLOCK risk rules failed. */
public class RiskCheckFailedException extends BusinessException {

    private final List<RiskCheck> failedChecks;

    public RiskCheckFailedException(List<RiskCheck> failedChecks) {
        super(HttpStatus.UNPROCESSABLE_ENTITY, "Payment blocked by risk checks: " + summarize(failedChecks));
        this.failedChecks = List.copyOf(failedChecks);
    }

    @Override
    public List<RiskCheck> getDetails() {
        return failedChecks;
    }

    private static String summarize(List<RiskCheck> checks) {
        return String.join("; ", checks.stream().map(RiskCheck::message).toList());
    }
}
