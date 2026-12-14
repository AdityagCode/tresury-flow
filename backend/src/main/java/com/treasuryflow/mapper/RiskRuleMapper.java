package com.treasuryflow.mapper;

import com.treasuryflow.dto.response.RiskRuleResponse;
import com.treasuryflow.entity.RiskRuleConfig;
import org.springframework.stereotype.Component;

import static com.treasuryflow.util.TimeConversions.toInstant;

@Component
public class RiskRuleMapper {

    public RiskRuleResponse toResponse(RiskRuleConfig rule) {
        return new RiskRuleResponse(
                rule.getId(),
                rule.getCode(),
                rule.getDescription(),
                rule.getAction(),
                rule.isEnabled(),
                rule.getParams(),
                toInstant(rule.getUpdatedAt()));
    }
}
