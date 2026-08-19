package com.qinyadan.risk.online.application;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.qinyadan.risk.contracts.decision.DecisionFact;
import com.qinyadan.risk.contracts.decision.DecisionRequest;
import com.qinyadan.risk.contracts.decision.DecisionResponse;
import com.qinyadan.risk.online.feature.FeatureUnavailableException;
import com.qinyadan.risk.online.feature.OnlineFeatureAdapter;
import com.qinyadan.risk.online.runtime.RuntimeSnapshotStore;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;

class DecisionApplicationServiceTest {
    @Test
    void returnsTheFirstDecisionForTheSameTenantScopedRequest() {
        RuntimeSnapshotStore snapshots = new RuntimeSnapshotStore();
        snapshots.prepare(
                "tenant-a",
                "workspace-a",
                "app-a",
                "prod",
                "1",
                java.util.List.of(
                        new RuntimeSnapshotStore.RuntimeRuleSpec(
                                "rule-1", "amount > 100", "HIGH", "REJECT", 100)));
        snapshots.activate("tenant-a", "workspace-a", "app-a", "prod", "1");
        CountingIdempotencyStore idempotency = new CountingIdempotencyStore();
        CountingDecisionFactPublisher publisher = new CountingDecisionFactPublisher();
        DecisionApplicationService service =
                new DecisionApplicationService(
                        snapshots,
                        idempotency,
                        publisher,
                        (request, names, timeout) ->
                                new OnlineFeatureAdapter.FeatureSnapshot(Map.of(), "request", 1));
        DecisionRequest request = request("request-1", "decision-1");

        DecisionResponse first = service.decide(request);
        request.setDecisionId("decision-2");
        DecisionResponse replay = service.decide(request);

        assertEquals(first, replay);
        assertEquals("decision-1", replay.decisionId());
        assertEquals(1, idempotency.executions.get());
        assertEquals(1, publisher.publications.get());
    }

    @Test
    void enrichesMissingRuleFeaturesFromTheOnlineAdapter() {
        RuntimeSnapshotStore snapshots = new RuntimeSnapshotStore();
        snapshots.prepare(
                "tenant-a",
                "workspace-a",
                "app-a",
                "prod",
                "1",
                "FAIL_CLOSED",
                "REVIEW",
                500,
                java.util.List.of(
                        new RuntimeSnapshotStore.RuntimeRuleSpec(
                                "rule-velocity",
                                "velocity > 3",
                                "HIGH",
                                "BLOCK",
                                100,
                                java.util.List.of("velocity"))));
        snapshots.activate("tenant-a", "workspace-a", "app-a", "prod", "1");
        DecisionApplicationService service =
                new DecisionApplicationService(
                        snapshots,
                        new CountingIdempotencyStore(),
                        new CountingDecisionFactPublisher(),
                        (request, names, timeout) ->
                                new OnlineFeatureAdapter.FeatureSnapshot(
                                        Map.of("velocity", 5),
                                        "feature-v7",
                                        System.currentTimeMillis()));

        DecisionResponse response = service.decide(request("request-feature", "decision-feature"));

        assertEquals("BLOCK", response.action());
        assertEquals(false, response.degraded());
        assertEquals("feature-v7", response.featureVersion());
    }

    @Test
    void exposesFailOpenAsADegradedDecisionWhenFeatureStoreFails() {
        RuntimeSnapshotStore snapshots = new RuntimeSnapshotStore();
        snapshots.prepare(
                "tenant-a",
                "workspace-a",
                "app-a",
                "prod",
                "1",
                "FAIL_OPEN",
                "REVIEW",
                500,
                java.util.List.of(
                        new RuntimeSnapshotStore.RuntimeRuleSpec(
                                "rule-velocity",
                                "velocity > 3",
                                "HIGH",
                                "BLOCK",
                                100,
                                java.util.List.of("velocity"))));
        snapshots.activate("tenant-a", "workspace-a", "app-a", "prod", "1");
        CountingDecisionFactPublisher publisher = new CountingDecisionFactPublisher();
        DecisionApplicationService service =
                new DecisionApplicationService(
                        snapshots,
                        new CountingIdempotencyStore(),
                        publisher,
                        (request, names, timeout) -> {
                            throw new FeatureUnavailableException("FEATURE_STORE_TIMEOUT");
                        });

        DecisionResponse response =
                service.decide(request("request-fallback", "decision-fallback"));

        assertEquals("ALLOW", response.action());
        assertEquals(true, response.degraded());
        assertEquals("FEATURE_STORE_TIMEOUT", response.fallbackReason());
        assertEquals(true, publisher.lastFact.isDegraded());
    }

    private static DecisionRequest request(String requestId, String decisionId) {
        DecisionRequest request = new DecisionRequest();
        request.setRequestId(requestId);
        request.setDecisionId(decisionId);
        request.setTenantId("tenant-a");
        request.setWorkspaceId("workspace-a");
        request.setAppId("app-a");
        request.setEnvironment("prod");
        request.setSubjectId("subject-a");
        request.setEventType("PAYMENT");
        request.setRuntimeProfileVersion("1");
        request.setOccurredAt(1_700_000_000_000L);
        request.setFeatures(Map.of("amount", 120));
        return request;
    }

    private static final class CountingIdempotencyStore implements DecisionIdempotencyStore {
        private final Map<String, DecisionResponse> values = new ConcurrentHashMap<>();
        private final AtomicInteger executions = new AtomicInteger();

        @Override
        public DecisionResponse executeOnce(
                DecisionRequest request, Supplier<DecisionResponse> decision) {
            String key =
                    request.getTenantId()
                            + ":"
                            + request.getWorkspaceId()
                            + ":"
                            + request.getAppId()
                            + ":"
                            + request.getEnvironment()
                            + ":"
                            + request.getRequestId();
            return values.computeIfAbsent(
                    key,
                    ignored -> {
                        executions.incrementAndGet();
                        return decision.get();
                    });
        }
    }

    private static final class CountingDecisionFactPublisher implements DecisionFactPublisher {
        private final AtomicInteger publications = new AtomicInteger();
        private DecisionFact lastFact;

        @Override
        public void publish(DecisionFact fact) {
            publications.incrementAndGet();
            lastFact = fact;
        }
    }
}
