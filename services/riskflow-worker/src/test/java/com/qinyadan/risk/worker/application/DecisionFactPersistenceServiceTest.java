package com.qinyadan.risk.worker.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.qinyadan.risk.contracts.decision.DecisionFact;
import com.qinyadan.risk.contracts.decision.RiskLevel;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class DecisionFactPersistenceServiceTest {
    @Test void duplicateInboxStopsAllDownstreamWrites() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.update(anyString(), any(Object[].class))).thenReturn(0);
        DecisionFact fact = new DecisionFact(); fact.setDecisionId("01J00000000000000000000000"); fact.setEventId("01J00000000000000000000001"); fact.setTenantId("01J00000000000000000000002"); fact.setWorkspaceId("01J00000000000000000000003"); fact.setAppId("01J00000000000000000000004"); fact.setEnvironment("01J00000000000000000000005"); fact.setSubjectId("subject"); fact.setRuntimeProfileVersion("1"); fact.setRiskLevel(RiskLevel.LOW); fact.setRiskScore(1); fact.setAction("ALLOW"); fact.setOccurredAt(1); fact.setDecidedAt(1);
        var outcome = new DecisionFactPersistenceService(jdbc, new ObjectMapper()).persist(fact, new DecisionFactPersistenceService.RecordMetadata("risk.decision.fact.v1", 0, 1, fact.getDecisionId(), "worker"));
        assertEquals(DecisionFactPersistenceService.PersistOutcome.DUPLICATE, outcome);
        verify(jdbc, times(1)).update(anyString(), any(Object[].class));
    }
}
