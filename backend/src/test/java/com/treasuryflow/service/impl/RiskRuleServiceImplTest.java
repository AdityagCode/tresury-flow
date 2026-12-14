package com.treasuryflow.service.impl;

import com.treasuryflow.dto.AuditEvent;
import com.treasuryflow.dto.request.UpdateRiskRuleRequest;
import com.treasuryflow.dto.response.RiskRuleResponse;
import com.treasuryflow.entity.RiskRuleConfig;
import com.treasuryflow.enums.AuditAction;
import com.treasuryflow.enums.RiskAction;
import com.treasuryflow.enums.Role;
import com.treasuryflow.exception.InvalidRequestException;
import com.treasuryflow.mapper.RiskRuleMapper;
import com.treasuryflow.repository.PaymentRequestRepository;
import com.treasuryflow.repository.RiskRuleConfigRepository;
import com.treasuryflow.risk.RiskEngine;
import com.treasuryflow.risk.rules.BlocklistRule;
import com.treasuryflow.risk.rules.DuplicatePaymentRule;
import com.treasuryflow.security.AuthenticatedUser;
import com.treasuryflow.service.AuditService;
import com.treasuryflow.support.TestData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class RiskRuleServiceImplTest {

    private static final AuthenticatedUser ADMIN = new AuthenticatedUser(1L, "admin@test", Role.ADMIN);

    @Mock
    private RiskRuleConfigRepository ruleRepository;
    @Mock
    private PaymentRequestRepository paymentRepository;
    @Mock
    private AuditService auditService;

    private RiskRuleServiceImpl service;
    private RiskRuleConfig duplicateRule;
    private RiskRuleConfig blocklistRule;

    @BeforeEach
    void setUp() {
        RiskEngine engine = new RiskEngine(
                List.of(new DuplicatePaymentRule(paymentRepository), new BlocklistRule()), ruleRepository);
        service = new RiskRuleServiceImpl(ruleRepository, engine, new RiskRuleMapper(), auditService);

        duplicateRule = TestData.riskRule(4L, "DUPLICATE", RiskAction.FLAG, true, Map.of("windowHours", 24));
        blocklistRule = TestData.riskRule(3L, "BLOCKLIST", RiskAction.BLOCK, true, Map.of());
        when(ruleRepository.findById(4L)).thenReturn(Optional.of(duplicateRule));
        when(ruleRepository.findById(3L)).thenReturn(Optional.of(blocklistRule));
        when(ruleRepository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void changesOnlyTheFieldsGiven() {
        RiskRuleResponse result = service.updateRule(4L, new UpdateRiskRuleRequest(null, RiskAction.BLOCK, null), ADMIN);

        assertThat(result.action()).isEqualTo(RiskAction.BLOCK);
        assertThat(result.enabled()).isTrue();
        assertThat(result.params()).containsEntry("windowHours", 24);
    }

    @Test
    void validParametersAreSavedAndTheChangeIsAudited() {
        service.updateRule(4L, new UpdateRiskRuleRequest(null, null, Map.of("windowHours", 48)), ADMIN);

        assertThat(duplicateRule.getParams()).containsEntry("windowHours", 48);
        ArgumentCaptor<AuditEvent> audit = ArgumentCaptor.forClass(AuditEvent.class);
        verify(auditService).record(audit.capture());
        assertThat(audit.getValue().action()).isEqualTo(AuditAction.RISK_RULE_UPDATED);
        assertThat(audit.getValue().details()).containsKeys("before", "after");
    }

    @Test
    void invalidParametersAreRefusedAndNothingIsSaved() {
        assertThatThrownBy(() -> service.updateRule(4L,
                new UpdateRiskRuleRequest(null, null, Map.of("windowHours", -1)), ADMIN))
                .isInstanceOf(InvalidRequestException.class);

        verify(ruleRepository, never()).saveAndFlush(any());
        assertThat(duplicateRule.getParams()).containsEntry("windowHours", 24);
    }

    @Test
    void ruleWithoutParametersRefusesSome() {
        assertThatThrownBy(() -> service.updateRule(3L,
                new UpdateRiskRuleRequest(null, null, Map.of("x", 1)), ADMIN))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessage("Rule BLOCKLIST takes no parameters");
    }

    @Test
    void ruleCanBeDisabled() {
        service.updateRule(3L, new UpdateRiskRuleRequest(false, null, null), ADMIN);

        assertThat(blocklistRule.isEnabled()).isFalse();
    }

    @Test
    void emptyUpdateIsRefused() {
        assertThatThrownBy(() -> service.updateRule(4L, new UpdateRiskRuleRequest(null, null, null), ADMIN))
                .isInstanceOf(InvalidRequestException.class);
    }
}
