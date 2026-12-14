package com.treasuryflow.service;

import com.treasuryflow.dto.request.UpdateRiskRuleRequest;
import com.treasuryflow.dto.response.RiskRuleResponse;
import com.treasuryflow.security.AuthenticatedUser;

import java.util.List;

/** Admin configuration of the risk rules. Changes apply to payments created afterwards. */
public interface RiskRuleService {

    List<RiskRuleResponse> listRules();

    RiskRuleResponse updateRule(Long ruleId, UpdateRiskRuleRequest request, AuthenticatedUser admin);
}
