package com.treasuryflow.risk;

import com.treasuryflow.exception.InvalidRequestException;

import java.util.Map;

/**
 * One risk check (Strategy pattern). Each implementation is a Spring bean whose {@link #code()}
 * matches a row in the {@code risk_rules} table; that row says whether the rule runs, whether a
 * failure blocks or flags the payment, and the rule's parameters.
 */
public interface RiskRule {

    String code();

    RiskOutcome evaluate(RiskContext context, Map<String, Object> params);

    /**
     * Checks parameters an admin wants to save. Rules without parameters accept only an empty map.
     *
     * @throws InvalidRequestException if a parameter is missing, unknown or out of range
     */
    default void validateParams(Map<String, Object> params) {
        if (params != null && !params.isEmpty()) {
            throw new InvalidRequestException("Rule " + code() + " takes no parameters");
        }
    }
}
