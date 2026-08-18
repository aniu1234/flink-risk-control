package com.qinyadan.risk.online.application;

import com.qinyadan.risk.contracts.decision.DecisionRequest;
import com.qinyadan.risk.contracts.decision.DecisionResponse;
import com.qinyadan.risk.contracts.decision.RiskLevel;
import com.qinyadan.risk.online.runtime.RuntimeRule;
import com.qinyadan.risk.online.runtime.RuntimeSnapshot;
import com.qinyadan.risk.online.runtime.RuntimeSnapshotStore;
import com.qinyadan.risk.platform.id.RiskIds;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class DecisionApplicationService {
    private final RuntimeSnapshotStore snapshotStore;

    public DecisionApplicationService(RuntimeSnapshotStore snapshotStore) {
        this.snapshotStore = snapshotStore;
    }

    public DecisionResponse decide(DecisionRequest request) {
        if (request == null) throw new IllegalArgumentException("request must not be null");
        request.validate();
        RuntimeSnapshot snapshot = snapshotStore.require(request.getTenantId(), request.getWorkspaceId(),
                request.getAppId(), request.getEnvironment(), request.getRuntimeProfileVersion());
        Map<String, Object> context = new LinkedHashMap<>();
        context.putAll(request.getFeatures());
        context.putAll(request.getAttributes());
        context.put("subjectId", request.getSubjectId());
        context.put("eventType", request.getEventType());

        List<RuntimeRule> matched = snapshot.getRules().stream()
                .filter(rule -> rule.getCompiledRule().matches(context))
                .sorted(Comparator.comparingInt((RuntimeRule rule) -> rule.getRiskLevel().getScore())
                        .thenComparingInt(RuntimeRule::getWeight).reversed())
                .toList();
        RuntimeRule top = matched.isEmpty() ? null : matched.get(0);
        RiskLevel level = top == null ? RiskLevel.LOW : top.getRiskLevel();
        String action = top == null ? "ALLOW" : top.getAction();
        int score = top == null ? 0 : level.getScore();
        List<String> matchedIds = new ArrayList<>(matched.stream().map(RuntimeRule::getRuleId).toList());
        return new DecisionResponse(request.getRequestId(), request.getDecisionId(), RiskIds.eventId(),
                request.getTenantId(), request.getWorkspaceId(), request.getAppId(), request.getEnvironment(),
                request.getSubjectId(), snapshot.getRuntimeProfileVersion(), level, score, action,
                matchedIds, System.currentTimeMillis());
    }
}
