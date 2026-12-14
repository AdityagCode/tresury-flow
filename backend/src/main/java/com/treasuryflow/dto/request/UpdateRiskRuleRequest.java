package com.treasuryflow.dto.request;

import com.treasuryflow.enums.RiskAction;

import java.util.Map;

/** Fields left null are not changed. {@code params} replaces the rule's parameters as a whole. */
public record UpdateRiskRuleRequest(Boolean enabled, RiskAction action, Map<String, Object> params) {

    public boolean isEmpty() {
        return enabled == null && action == null && params == null;
    }
}
