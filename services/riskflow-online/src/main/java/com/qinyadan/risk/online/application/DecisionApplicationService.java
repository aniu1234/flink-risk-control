package com.qinyadan.risk.online.application;

import com.qinyadan.risk.contracts.decision.DecisionFact;
import com.qinyadan.risk.contracts.decision.DecisionRequest;
import com.qinyadan.risk.contracts.decision.DecisionResponse;
import com.qinyadan.risk.contracts.decision.RiskLevel;
import com.qinyadan.risk.online.feature.FeatureUnavailableException;
import com.qinyadan.risk.online.feature.OnlineFeatureAdapter;
import com.qinyadan.risk.online.quota.application.QuotaEnforcer;
import com.qinyadan.risk.online.runtime.RuntimeRule;
import com.qinyadan.risk.online.runtime.RuntimeSnapshot;
import com.qinyadan.risk.online.runtime.RuntimeSnapshotStore;
import com.qinyadan.risk.platform.id.RiskIds;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class DecisionApplicationService {
    private final RuntimeSnapshotStore snapshotStore;
    private final DecisionIdempotencyStore idempotencyStore;
    private final DecisionFactPublisher factPublisher;
    private final OnlineFeatureAdapter featureAdapter;
    private final QuotaEnforcer quotaEnforcer;

    public DecisionApplicationService(
            RuntimeSnapshotStore snapshotStore,
            DecisionIdempotencyStore idempotencyStore,
            DecisionFactPublisher factPublisher,
            OnlineFeatureAdapter featureAdapter) {
        this(
                snapshotStore,
                idempotencyStore,
                factPublisher,
                featureAdapter,
                (request, policy) -> {});
    }

    @Autowired
    public DecisionApplicationService(
            RuntimeSnapshotStore snapshotStore,
            DecisionIdempotencyStore idempotencyStore,
            DecisionFactPublisher factPublisher,
            OnlineFeatureAdapter featureAdapter,
            QuotaEnforcer quotaEnforcer) {
        this.snapshotStore = snapshotStore;
        this.idempotencyStore = idempotencyStore;
        this.factPublisher = factPublisher;
        this.featureAdapter = featureAdapter;
        this.quotaEnforcer = quotaEnforcer;
    }

    public DecisionResponse decide(DecisionRequest request) {
        if (request == null) throw new IllegalArgumentException("request must not be null");
        request.validate();
        return idempotencyStore.executeOnce(request, () -> evaluateAndPublish(request));
    }

    private DecisionResponse evaluateAndPublish(DecisionRequest request) {
        RuntimeSnapshot snapshot =
                snapshotStore.require(
                        request.getTenantId(),
                        request.getWorkspaceId(),
                        request.getAppId(),
                        request.getEnvironment(),
                        request.getRuntimeProfileVersion());
        quotaEnforcer.consume(request, snapshot.getQuotaPolicy());
        DecisionResponse response = evaluate(request, snapshot);
        factPublisher.publish(fact(request, response));
        return response;
    }

    private DecisionResponse evaluate(DecisionRequest request, RuntimeSnapshot snapshot) {
        long startedNanos = System.nanoTime();
        long deadlineNanos =
                startedNanos + TimeUnit.MILLISECONDS.toNanos(snapshot.getDecisionTimeoutMs());
        String eventId = RiskIds.eventId();
        Map<String, Object> context = new LinkedHashMap<>();
        context.putAll(request.getFeatures());
        context.putAll(request.getAttributes());
        context.put("subjectId", request.getSubjectId());
        context.put("eventType", request.getEventType());

        String featureVersion = "request";
        try {
            Set<String> requiredFeatures = new LinkedHashSet<>();
            snapshot.getRules().forEach(rule -> requiredFeatures.addAll(rule.getFeatureRefs()));
            if (!context.keySet().containsAll(requiredFeatures)) {
                var onlineFeatures =
                        featureAdapter.fetch(
                                request, requiredFeatures, remainingMillis(deadlineNanos));
                context.putAll(onlineFeatures.features());
                featureVersion = onlineFeatures.version();
            }
            ensureBudget(deadlineNanos);

            List<RuntimeRule> matched =
                    snapshot.getRules().stream()
                            .filter(rule -> rule.getCompiledRule().matches(context))
                            .sorted(
                                    Comparator.comparingInt(
                                                    (RuntimeRule rule) ->
                                                            rule.getRiskLevel().getScore())
                                            .thenComparingInt(RuntimeRule::getWeight)
                                            .reversed())
                            .toList();
            ensureBudget(deadlineNanos);
            RuntimeRule top = matched.isEmpty() ? null : matched.get(0);
            RiskLevel level = top == null ? RiskLevel.LOW : top.getRiskLevel();
            String action = top == null ? "ALLOW" : top.getAction();
            int score = top == null ? 0 : level.getScore();
            List<String> matchedIds =
                    new ArrayList<>(matched.stream().map(RuntimeRule::getRuleId).toList());
            return response(
                    request,
                    snapshot,
                    eventId,
                    level,
                    score,
                    action,
                    matchedIds,
                    false,
                    null,
                    featureVersion,
                    startedNanos);
        } catch (FeatureUnavailableException unavailable) {
            return fallback(
                    request,
                    snapshot,
                    eventId,
                    unavailable.reasonCode(),
                    featureVersion,
                    startedNanos);
        } catch (DecisionBudgetExceeded timeout) {
            return fallback(
                    request, snapshot, eventId, "DECISION_TIMEOUT", featureVersion, startedNanos);
        }
    }

    private static DecisionResponse fallback(
            DecisionRequest request,
            RuntimeSnapshot snapshot,
            String eventId,
            String reason,
            String featureVersion,
            long startedNanos) {
        String action =
                switch (snapshot.getFailPolicy()) {
                    case "FAIL_OPEN" -> "ALLOW";
                    case "FAIL_CLOSED" -> "BLOCK";
                    case "STATIC_ACTION" -> snapshot.getStaticFailAction();
                    default -> throw new IllegalStateException("runtime fail policy is invalid");
                };
        RiskLevel level = fallbackLevel(action);
        return response(
                request,
                snapshot,
                eventId,
                level,
                level.getScore(),
                action,
                List.of(),
                true,
                reason,
                featureVersion,
                startedNanos);
    }

    private static RiskLevel fallbackLevel(String action) {
        return switch (action) {
            case "ALLOW" -> RiskLevel.LOW;
            case "WARN" -> RiskLevel.MEDIUM;
            case "VERIFY", "REVIEW", "LIMIT" -> RiskLevel.HIGH;
            case "DISABLE", "BLOCK" -> RiskLevel.CRITICAL;
            default -> throw new IllegalStateException("runtime fallback action is invalid");
        };
    }

    private static DecisionResponse response(
            DecisionRequest request,
            RuntimeSnapshot snapshot,
            String eventId,
            RiskLevel level,
            int score,
            String action,
            List<String> matchedIds,
            boolean degraded,
            String reason,
            String featureVersion,
            long startedNanos) {
        return new DecisionResponse(
                request.getRequestId(),
                request.getDecisionId(),
                eventId,
                request.getTenantId(),
                request.getWorkspaceId(),
                request.getAppId(),
                request.getEnvironment(),
                request.getSubjectId(),
                snapshot.getRuntimeProfileVersion(),
                level,
                score,
                action,
                matchedIds,
                degraded,
                reason,
                featureVersion,
                elapsedMillis(startedNanos),
                System.currentTimeMillis());
    }

    private static long remainingMillis(long deadlineNanos) {
        long remaining = deadlineNanos - System.nanoTime();
        if (remaining <= 0) throw new DecisionBudgetExceeded();
        return Math.max(1L, TimeUnit.NANOSECONDS.toMillis(remaining));
    }

    private static void ensureBudget(long deadlineNanos) {
        if (System.nanoTime() >= deadlineNanos) throw new DecisionBudgetExceeded();
    }

    private static long elapsedMillis(long startedNanos) {
        return Math.max(0L, TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedNanos));
    }

    private static final class DecisionBudgetExceeded extends RuntimeException {}

    private static DecisionFact fact(DecisionRequest request, DecisionResponse response) {
        DecisionFact fact = new DecisionFact();
        fact.setRequestId(request.getRequestId());
        fact.setDecisionId(response.decisionId());
        fact.setEventId(response.eventId());
        fact.setTenantId(response.tenantId());
        fact.setWorkspaceId(response.workspaceId());
        fact.setAppId(response.appId());
        fact.setEnvironment(response.environment());
        fact.setSubjectId(response.subjectId());
        fact.setRuntimeProfileVersion(response.runtimeProfileVersion());
        fact.setRiskLevel(response.riskLevel());
        fact.setRiskScore(response.riskScore());
        fact.setAction(response.action());
        fact.setDegraded(response.degraded());
        fact.setFallbackReason(response.fallbackReason());
        fact.setFeatureVersion(response.featureVersion());
        fact.setLatencyMs(response.latencyMs());
        fact.setOccurredAt(request.getOccurredAt());
        fact.setDecidedAt(response.decidedAt());
        fact.setMatchedRuleIds(response.matchedRuleIds());
        Map<String, Object> explanation = new LinkedHashMap<>();
        explanation.put("eventType", request.getEventType());
        explanation.put("matchedRuleCount", response.matchedRuleIds().size());
        explanation.put("degraded", response.degraded());
        if (response.fallbackReason() != null)
            explanation.put("fallbackReason", response.fallbackReason());
        fact.setExplanation(explanation);
        fact.validate();
        return fact;
    }
}
