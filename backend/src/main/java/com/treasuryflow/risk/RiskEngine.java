package com.treasuryflow.risk;

import com.treasuryflow.entity.RiskRuleConfig;
import com.treasuryflow.repository.RiskRuleConfigRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Runs every enabled rule against a proposed payment. Adding a rule means adding one
 * {@link RiskRule} bean and one {@code risk_rules} row; the engine itself does not change.
 */
@Slf4j
@Component
public class RiskEngine {

    private final Map<String, RiskRule> rulesByCode;
    private final RiskRuleConfigRepository configRepository;

    public RiskEngine(List<RiskRule> rules, RiskRuleConfigRepository configRepository) {
        this.rulesByCode = rules.stream().collect(Collectors.toUnmodifiableMap(RiskRule::code, Function.identity()));
        this.configRepository = configRepository;
    }

    @Transactional(readOnly = true)
    public RiskAssessment assess(RiskContext context) {
        List<RiskCheck> checks = new ArrayList<>();
        List<RiskRuleConfig> enabled = configRepository.findByEnabledTrue().stream()
                .sorted(Comparator.comparing(RiskRuleConfig::getId))
                .toList();
        for (RiskRuleConfig config : enabled) {
            findRule(config.getCode()).ifPresent(rule -> {
                RiskOutcome outcome = rule.evaluate(context, config.getParams());
                checks.add(new RiskCheck(config.getCode(), config.getAction(), outcome.passed(), outcome.message()));
            });
        }
        return new RiskAssessment(checks);
    }

    /** The rule implementing {@code code}, for validating parameters before they are saved. */
    public Optional<RiskRule> findRule(String code) {
        RiskRule rule = rulesByCode.get(code);
        if (rule == null) {
            log.warn("Risk rule {} is configured but has no implementation; skipping it", code);
        }
        return Optional.ofNullable(rule);
    }
}
