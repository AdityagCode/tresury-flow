package com.treasuryflow.controller;

import com.treasuryflow.dto.request.UpdateRiskRuleRequest;
import com.treasuryflow.dto.response.RiskRuleResponse;
import com.treasuryflow.security.AuthenticatedUser;
import com.treasuryflow.service.RiskRuleService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin/risk-rules")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AdminRiskRuleController {

    private final RiskRuleService riskRuleService;

    @GetMapping
    public List<RiskRuleResponse> list() {
        return riskRuleService.listRules();
    }

    @PatchMapping("/{id}")
    public RiskRuleResponse update(@PathVariable Long id,
                                   @RequestBody UpdateRiskRuleRequest request,
                                   @AuthenticationPrincipal AuthenticatedUser admin) {
        return riskRuleService.updateRule(id, request, admin);
    }
}
