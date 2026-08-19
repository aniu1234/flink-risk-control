package com.qinyadan.risk.contracts.decision;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class DecisionFactContractTest {

    @Test
    void requiresRequestLinkBeforePublication() {
        DecisionFact fact = fact();

        assertThrows(IllegalArgumentException.class, fact::validatePublished);
        fact.setDecisionRequestId("drq_0000000000000000000000");
        assertDoesNotThrow(fact::validatePublished);
    }

    @Test
    void degradedDecisionRequiresFallbackReason() {
        DecisionFact fact = fact();
        fact.setDegraded(true);

        assertThrows(IllegalArgumentException.class, fact::validate);
        fact.setFallbackReason("FEATURE_STORE_TIMEOUT");
        assertDoesNotThrow(fact::validate);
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
}
