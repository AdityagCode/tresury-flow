package com.treasuryflow.service.impl;

import com.treasuryflow.dto.AuditEvent;
import com.treasuryflow.dto.request.UpdateRiskRuleRequest;
import com.treasuryflow.dto.response.RiskRuleResponse;
import com.treasuryflow.entity.RiskRuleConfig;
import com.treasuryflow.enums.AuditAction;
import com.treasuryflow.exception.InvalidRequestException;
import com.treasuryflow.exception.ResourceNotFoundException;
import com.treasuryflow.mapper.RiskRuleMapper;
import com.treasuryflow.repository.RiskRuleConfigRepository;
import com.treasuryflow.risk.RiskEngine;
import com.treasuryflow.risk.RiskRule;
import com.treasuryflow.security.AuthenticatedUser;
import com.treasuryflow.service.AuditService;
import com.treasuryflow.service.RiskRuleService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class RiskRuleServiceImpl implements RiskRuleService {

    private static final String RISK_RULE_ENTITY = "RISK_RULE";

    private final RiskRuleConfigRepository ruleRepository;
    private final RiskEngine riskEngine;
    private final RiskRuleMapper ruleMapper;
    private final AuditService auditService;

    @Override
    @Transactional(readOnly = true)
    public List<RiskRuleResponse> listRules() {
        return ruleRepository.findAll(Sort.by("id")).stream().map(ruleMapper::toResponse).toList();
    }

    @Override
    @Transactional
    public RiskRuleResponse updateRule(Long ruleId, UpdateRiskRuleRequest request, AuthenticatedUser admin) {
        if (request.isEmpty()) {
            throw new InvalidRequestException("Give at least one of: enabled, action, params");
        }
        RiskRuleConfig rule = ruleRepository.findById(ruleId)
                .orElseThrow(() -> new ResourceNotFoundException("Risk rule", ruleId));
        RiskRuleResponse before = ruleMapper.toResponse(rule);

        if (request.params() != null) {
            implementationOf(rule).validateParams(request.params());
            rule.setParams(request.params());
        }
        if (request.action() != null) {
            rule.setAction(request.action());
        }
        if (request.enabled() != null) {
            rule.setEnabled(request.enabled());
        }

        RiskRuleResponse after = ruleMapper.toResponse(ruleRepository.saveAndFlush(rule));
        auditService.record(new AuditEvent(AuditAction.RISK_RULE_UPDATED, admin.id(), RISK_RULE_ENTITY, ruleId,
                changes(before, after), null));
        return after;
    }

    private RiskRule implementationOf(RiskRuleConfig rule) {
        return riskEngine.findRule(rule.getCode())
                .orElseThrow(() -> new InvalidRequestException("Rule " + rule.getCode() + " has no implementation"));
    }

    private static Map<String, Object> changes(RiskRuleResponse before, RiskRuleResponse after) {
        Map<String, Object> changes = new LinkedHashMap<>();
        changes.put("code", after.code());
        changes.put("before", Map.of("enabled", before.enabled(), "action", before.action(), "params", before.params()));
        changes.put("after", Map.of("enabled", after.enabled(), "action", after.action(), "params", after.params()));
        return changes;
    }
}
