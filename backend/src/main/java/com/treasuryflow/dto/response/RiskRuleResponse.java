package com.treasuryflow.dto.response;

import com.treasuryflow.enums.RiskAction;

import java.time.Instant;
import java.util.Map;

public record RiskRuleResponse(
        Long id,
        String code,
        String description,
        RiskAction action,
        boolean enabled,
        Map<String, Object> params,
        Instant updatedAt) {
}
