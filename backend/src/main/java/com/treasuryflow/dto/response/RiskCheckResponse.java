package com.treasuryflow.dto.response;

import com.treasuryflow.enums.RiskAction;

/** One risk rule's result for a payment, as the reviewer sees it. */
public record RiskCheckResponse(String ruleCode, RiskAction action, boolean passed, String message) {
}
