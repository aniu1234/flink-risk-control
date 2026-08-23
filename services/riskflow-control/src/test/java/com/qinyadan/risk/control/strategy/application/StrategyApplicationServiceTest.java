package com.qinyadan.risk.control.strategy.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.qinyadan.risk.control.strategy.api.CreateRuleRequest;
import com.qinyadan.risk.control.strategy.api.CreateRuleVersionRequest;
import com.qinyadan.risk.control.strategy.infrastructure.RuleDefinitionEntity;
import com.qinyadan.risk.control.strategy.infrastructure.RuleDefinitionMapper;
import com.qinyadan.risk.control.strategy.infrastructure.RuleSetEntity;
import com.qinyadan.risk.control.strategy.infrastructure.RuleSetMapper;
import com.qinyadan.risk.control.strategy.infrastructure.RuleVersionEntity;
import com.qinyadan.risk.control.strategy.infrastructure.RuleVersionMapper;
import com.qinyadan.risk.control.tenant.application.ApplicationApplicationService;
import com.qinyadan.risk.control.tenant.application.EnvironmentApplicationService;
import com.qinyadan.risk.control.tenant.application.WorkspaceApplicationService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class StrategyApplicationServiceTest {
    private final RuleSetMapper ruleSetMapper = mock(RuleSetMapper.class);
    private final RuleDefinitionMapper ruleDefinitionMapper = mock(RuleDefinitionMapper.class);
    private final RuleVersionMapper ruleVersionMapper = mock(RuleVersionMapper.class);
    private final StrategyApplicationService service =
            new StrategyApplicationService(
                    ruleSetMapper,
                    ruleDefinitionMapper,
                    ruleVersionMapper,
                    mock(WorkspaceApplicationService.class),
                    mock(ApplicationApplicationService.class),
                    mock(EnvironmentApplicationService.class));

    @Test
    @SuppressWarnings("unchecked")
    void createRulePersistsAndReturnsWorkspaceScope() {
        when(ruleSetMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(ruleSet());
        when(ruleDefinitionMapper.insert(any(RuleDefinitionEntity.class))).thenReturn(1);

        var result =
                service.createRule(
                        "tenant-1",
                        "workspace-1",
                        "app-1",
                        "environment-1",
                        "rule-set-1",
                        new CreateRuleRequest(
                                "ORDER_AMOUNT",
                                "订单金额",
                                "STANDARD",
                                "EXPRESSION",
                                "HIGH",
                                "REVIEW",
                                10,
                                80,
                                null,
                                null),
                        "operator-1",
                        "request-1",
                        "trace-1");

        ArgumentCaptor<RuleDefinitionEntity> saved =
                ArgumentCaptor.forClass(RuleDefinitionEntity.class);
        verify(ruleDefinitionMapper).insert(saved.capture());
        assertEquals("workspace-1", saved.getValue().getWorkspaceId());
        assertEquals("workspace-1", result.workspaceId());
    }

    @Test
    @SuppressWarnings("unchecked")
    void createVersionPersistsAndReturnsWorkspaceScope() {
        when(ruleSetMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(ruleSet());
        when(ruleDefinitionMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(rule());
        when(ruleVersionMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(null);
        when(ruleVersionMapper.insert(any(RuleVersionEntity.class))).thenReturn(1);

        var result =
                service.createVersion(
                        "tenant-1",
                        "workspace-1",
                        "app-1",
                        "environment-1",
                        "rule-set-1",
                        "rule-1",
                        new CreateRuleVersionRequest(
                                null, "AVIATOR", "amount > 1000", "{}", "[]", null, null),
                        "operator-1",
                        "request-1",
                        "trace-1");

        ArgumentCaptor<RuleVersionEntity> saved = ArgumentCaptor.forClass(RuleVersionEntity.class);
        verify(ruleVersionMapper).insert(saved.capture());
        assertEquals("workspace-1", saved.getValue().getWorkspaceId());
        assertEquals("workspace-1", result.workspaceId());
    }

    private static RuleSetEntity ruleSet() {
        RuleSetEntity value = new RuleSetEntity();
        value.setRuleSetId("rule-set-1");
        value.setTenantId("tenant-1");
        value.setWorkspaceId("workspace-1");
        value.setAppId("app-1");
        value.setEnvironmentId("environment-1");
        value.setDraftVersionNo(0L);
        return value;
    }

    private static RuleDefinitionEntity rule() {
        RuleDefinitionEntity value = new RuleDefinitionEntity();
        value.setRuleId("rule-1");
        value.setRuleSetId("rule-set-1");
        value.setTenantId("tenant-1");
        value.setWorkspaceId("workspace-1");
        value.setAppId("app-1");
        value.setEnvironmentId("environment-1");
        value.setCurrentVersionNo(0L);
        return value;
    }
}
