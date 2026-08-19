package com.qinyadan.risk.worker.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.qinyadan.risk.contracts.decision.DecisionFact;
import com.qinyadan.risk.contracts.decision.RiskLevel;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.jdbc.core.JdbcTemplate;

class DecisionFactPersistenceServiceTest {
    @Test
    void duplicateInboxStopsAllDownstreamWrites() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.update(anyString(), any(Object[].class))).thenReturn(0);
        DecisionFact fact = new DecisionFact();
        fact.setDecisionId("01J00000000000000000000000");
        fact.setDecisionRequestId("01J00000000000000000000009");
        fact.setRequestId("request-1");
        fact.setEventId("01J00000000000000000000001");
        fact.setTenantId("01J00000000000000000000002");
        fact.setWorkspaceId("01J00000000000000000000003");
        fact.setAppId("01J00000000000000000000004");
        fact.setEnvironment("01J00000000000000000000005");
        fact.setSubjectId("subject");
        fact.setRuntimeProfileVersion("1");
        fact.setRiskLevel(RiskLevel.LOW);
        fact.setRiskScore(1);
        fact.setAction("ALLOW");
        fact.setOccurredAt(1);
        fact.setDecidedAt(1);
        var outcome =
                new DecisionFactPersistenceService(jdbc, new ObjectMapper())
                        .persist(
                                fact,
                                new DecisionFactPersistenceService.RecordMetadata(
                                        "risk.decision.fact.v1",
                                        0,
                                        1,
                                        fact.getDecisionId(),
                                        "worker"));
        assertEquals(DecisionFactPersistenceService.PersistOutcome.DUPLICATE, outcome);
        verify(jdbc, times(1)).update(anyString(), any(Object[].class));
    }

    @Test
    void degradedFactIsPersistedWithFallbackMetadata() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.update(anyString(), any(Object[].class))).thenReturn(1);
        DecisionFact fact = new DecisionFact();
        fact.setDecisionId("01J00000000000000000000000");
        fact.setDecisionRequestId("01J00000000000000000000009");
        fact.setRequestId("request-2");
        fact.setEventId("01J00000000000000000000001");
        fact.setTenantId("01J00000000000000000000002");
        fact.setWorkspaceId("01J00000000000000000000003");
        fact.setAppId("01J00000000000000000000004");
        fact.setEnvironment("01J00000000000000000000005");
        fact.setSubjectId("subject");
        fact.setRuntimeProfileVersion("1");
        fact.setRiskLevel(RiskLevel.LOW);
        fact.setRiskScore(0);
        fact.setAction("ALLOW");
        fact.setDegraded(true);
        fact.setFallbackReason("FEATURE_STORE_TIMEOUT");
        fact.setFeatureVersion("request");
        fact.setLatencyMs(12);
        fact.setOccurredAt(1);
        fact.setDecidedAt(1);

        var outcome =
                new DecisionFactPersistenceService(jdbc, new ObjectMapper())
                        .persist(
                                fact,
                                new DecisionFactPersistenceService.RecordMetadata(
                                        "risk.decision.fact.v1",
                                        0,
                                        2,
                                        fact.getDecisionId(),
                                        "worker"));

        ArgumentCaptor<Object[]> arguments = ArgumentCaptor.forClass(Object[].class);
        verify(jdbc).update(contains("INSERT IGNORE INTO decision_fact"), arguments.capture());
        assertEquals(DecisionFactPersistenceService.PersistOutcome.PERSISTED, outcome);
        assertEquals("DEGRADED", arguments.getValue()[12]);
        assertEquals(true, arguments.getValue()[17]);
        assertEquals("FEATURE_STORE_TIMEOUT", arguments.getValue()[18]);
    }
}
