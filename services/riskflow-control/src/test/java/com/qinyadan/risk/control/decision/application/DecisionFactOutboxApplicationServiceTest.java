package com.qinyadan.risk.control.decision.application;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.qinyadan.risk.contracts.decision.DecisionFact;
import com.qinyadan.risk.contracts.decision.RiskLevel;
import com.qinyadan.risk.control.decision.infrastructure.DecisionRequestEntity;
import com.qinyadan.risk.control.decision.infrastructure.DecisionRequestMapper;
import com.qinyadan.risk.control.outbox.infrastructure.OutboxEventEntity;
import com.qinyadan.risk.control.outbox.infrastructure.OutboxEventMapper;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class DecisionFactOutboxApplicationServiceTest {
    private final DecisionRequestMapper requestMapper = mock(DecisionRequestMapper.class);
    private final OutboxEventMapper outboxMapper = mock(OutboxEventMapper.class);
    private final DecisionFactOutboxApplicationService service =
            new DecisionFactOutboxApplicationService(
                    requestMapper, outboxMapper, new ObjectMapper());

    @Test
    void storesRequestAndOutboxInThePublicationTransaction() {
        var receipt = service.publish(fact());

        assertFalse(receipt.duplicate());
        verify(requestMapper).insert(any(DecisionRequestEntity.class));
        verify(outboxMapper).insert(any(OutboxEventEntity.class));
    }

    @Test
    void returnsDuplicateWhenRequestAndOutboxAlreadyExist() {
        when(requestMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(existing());
        OutboxEventEntity outbox = new OutboxEventEntity();
        outbox.setAggregateId("dec_0000000000000000000000");
        when(outboxMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(outbox);

        var receipt = service.publish(fact());

        assertTrue(receipt.duplicate());
        assertFalse(receipt.compensated());
        verify(requestMapper, never()).insert(any(DecisionRequestEntity.class));
        verify(outboxMapper, never()).insert(any(OutboxEventEntity.class));
    }

    @Test
    void CompensatesAMissingOutboxForAnAcceptedRequest() {
        when(requestMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(existing());

        var receipt = service.publish(fact());

        assertTrue(receipt.duplicate());
        assertTrue(receipt.compensated());
        verify(outboxMapper).insert(any(OutboxEventEntity.class));
    }

    private static DecisionFact fact() {
        DecisionFact fact = new DecisionFact();
        fact.setDecisionId("dec_0000000000000000000000");
        fact.setRequestId("request-1");
        fact.setEventId("evt_0000000000000000000000");
        fact.setTenantId("tenant-1");
        fact.setWorkspaceId("workspace-1");
        fact.setAppId("app-1");
        fact.setEnvironment("prod");
        fact.setSubjectId("subject-1");
        fact.setRuntimeProfileVersion("1");
        fact.setRiskLevel(RiskLevel.LOW);
        fact.setRiskScore(0);
        fact.setAction("ALLOW");
        fact.setOccurredAt(1L);
        fact.setDecidedAt(2L);
        return fact;
    }

    private static DecisionRequestEntity existing() {
        DecisionRequestEntity entity = new DecisionRequestEntity();
        entity.setDecisionRequestId("drq_0000000000000000000000");
        entity.setTenantId("tenant-1");
        entity.setWorkspaceId("workspace-1");
        entity.setAppId("app-1");
        entity.setEnvironmentId("prod");
        entity.setRequestId("request-1");
        entity.setEventId("evt_0000000000000000000000");
        entity.setReceivedAt(LocalDateTime.now(ZoneOffset.UTC));
        return entity;
    }
}
