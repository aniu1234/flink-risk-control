package com.qinyadan.risk.streaming.runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.qinyadan.risk.contracts.decision.DecisionFact;
import com.qinyadan.risk.contracts.decision.RiskLevel;
import com.qinyadan.risk.streaming.cep.PatternMatchResult;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class StreamingRuleEvaluatorTest {
    @Test
    void returnsAllMatchesAndChoosesTheMostSevereRuleDeterministically() {
        StreamingRuntimeSnapshot snapshot =
                new StreamingRuntimeSnapshot(
                        new RuntimeScopeKey("tenant-a", "workspace-a", "app-a", "PROD"),
                        "release-1",
                        "snapshot-1",
                        3,
                        "FAIL_CLOSED",
                        "REVIEW",
                        List.of(
                                rule("warn", RiskLevel.MEDIUM, "WARN", 90),
                                rule("block", RiskLevel.CRITICAL, "BLOCK", 10)));

        DecisionFact fact = new StreamingRuleEvaluator(snapshot).evaluate(match());

        assertEquals("BLOCK", fact.getAction());
        assertEquals(RiskLevel.CRITICAL, fact.getRiskLevel());
        assertEquals(List.of("block", "warn"), fact.getMatchedRuleIds());
        assertFalse(fact.isDegraded());
    }

    @Test
    void emitsExplicitFailClosedFactWhenSnapshotIsUnavailable() {
        DecisionFact fact = StreamingRuleEvaluator.unloaded(match());

        assertTrue(fact.isDegraded());
        assertEquals("RUNTIME_SNAPSHOT_UNAVAILABLE", fact.getFallbackReason());
        assertEquals("REVIEW", fact.getAction());
        assertEquals("UNLOADED", fact.getRuntimeProfileVersion());
    }

    private static StreamingRuleSpec rule(String id, RiskLevel level, String action, int weight) {
        return new StreamingRuleSpec(
                id,
                id,
                "CEP",
                "patternType == \"LOGIN_FAILURE\" && failCount >= 3",
                level,
                action,
                10,
                weight);
    }

    private static PatternMatchResult match() {
        PatternMatchResult match = new PatternMatchResult("subject-1", "LOGIN", "LOGIN_FAILURE");
        match.setTenantId("tenant-a");
        match.setWorkspaceId("workspace-a");
        match.setAppId("app-a");
        match.setEnvironment("PROD");
        match.setSubjectType("USER");
        match.setEventId("event-3");
        match.setRequestId("request-3");
        match.setOccurredAt(System.currentTimeMillis());
        match.setContext(Map.of("patternType", "LOGIN_FAILURE", "failCount", 3));
        return match;
    }
}
