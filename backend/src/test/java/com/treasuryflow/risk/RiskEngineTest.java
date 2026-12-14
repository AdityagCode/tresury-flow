package com.treasuryflow.risk;

import com.treasuryflow.enums.RiskAction;
import com.treasuryflow.repository.RiskRuleConfigRepository;
import com.treasuryflow.support.TestData;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RiskEngineTest {

    private static final RiskContext CONTEXT =
            new RiskContext(TestData.vendor(4L), TestData.account(1L), BigDecimal.TEN, Instant.now());

    @Mock
    private RiskRuleConfigRepository configRepository;

    @Test
    void runsEnabledRulesInIdOrderWithTheirConfiguredAction() {
        RiskEngine engine = new RiskEngine(List.of(fixedRule("B", false), fixedRule("A", true)), configRepository);
        when(configRepository.findByEnabledTrue()).thenReturn(List.of(
                TestData.riskRule(2L, "B", RiskAction.FLAG, true, Map.of()),
                TestData.riskRule(1L, "A", RiskAction.BLOCK, true, Map.of())));

        RiskAssessment assessment = engine.assess(CONTEXT);

        assertThat(assessment.checks())
                .extracting(RiskCheck::ruleCode, RiskCheck::action, RiskCheck::passed)
                .containsExactly(tuple("A", RiskAction.BLOCK, true), tuple("B", RiskAction.FLAG, false));
        assertThat(assessment.isBlocked()).isFalse();
    }

    @Test
    void aFailedBlockRuleBlocks() {
        RiskEngine engine = new RiskEngine(List.of(fixedRule("A", false)), configRepository);
        when(configRepository.findByEnabledTrue()).thenReturn(List.of(
                TestData.riskRule(1L, "A", RiskAction.BLOCK, true, Map.of())));

        RiskAssessment assessment = engine.assess(CONTEXT);

        assertThat(assessment.isBlocked()).isTrue();
        assertThat(assessment.blockingFailures()).extracting(RiskCheck::ruleCode).containsExactly("A");
    }

    @Test
    void configuredRuleWithoutAnImplementationIsSkipped() {
        RiskEngine engine = new RiskEngine(List.of(fixedRule("A", true)), configRepository);
        when(configRepository.findByEnabledTrue()).thenReturn(List.of(
                TestData.riskRule(1L, "A", RiskAction.BLOCK, true, Map.of()),
                TestData.riskRule(2L, "UNKNOWN", RiskAction.BLOCK, true, Map.of())));

        assertThat(engine.assess(CONTEXT).checks()).extracting(RiskCheck::ruleCode).containsExactly("A");
    }

    @Test
    void passesTheRuleItsParameters() {
        RiskRule paramEcho = new RiskRule() {
            @Override
            public String code() {
                return "ECHO";
            }

            @Override
            public RiskOutcome evaluate(RiskContext context, Map<String, Object> params) {
                return RiskOutcome.pass("window=" + params.get("windowHours"));
            }
        };
        RiskEngine engine = new RiskEngine(List.of(paramEcho), configRepository);
        when(configRepository.findByEnabledTrue()).thenReturn(List.of(
                TestData.riskRule(1L, "ECHO", RiskAction.FLAG, true, Map.of("windowHours", 6))));

        assertThat(engine.assess(CONTEXT).checks().get(0).message()).isEqualTo("window=6");
    }

    private static RiskRule fixedRule(String code, boolean passes) {
        return new RiskRule() {
            @Override
            public String code() {
                return code;
            }

            @Override
            public RiskOutcome evaluate(RiskContext context, Map<String, Object> params) {
                return passes ? RiskOutcome.pass(code + " ok") : RiskOutcome.fail(code + " failed");
            }
        };
    }
}
