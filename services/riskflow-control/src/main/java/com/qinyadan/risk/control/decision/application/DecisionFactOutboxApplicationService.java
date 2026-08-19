package com.qinyadan.risk.control.decision.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.qinyadan.risk.contracts.decision.DecisionFact;
import com.qinyadan.risk.contracts.decision.DecisionFactPublishReceipt;
import com.qinyadan.risk.control.decision.infrastructure.DecisionRequestEntity;
import com.qinyadan.risk.control.decision.infrastructure.DecisionRequestMapper;
import com.qinyadan.risk.control.outbox.infrastructure.OutboxEventEntity;
import com.qinyadan.risk.control.outbox.infrastructure.OutboxEventMapper;
import com.qinyadan.risk.platform.id.RiskIds;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.HexFormat;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class DecisionFactOutboxApplicationService {
    private static final String AGGREGATE_TYPE = "DECISION_FACT";
    private static final String EVENT_TYPE = "DECISION_FACT_PUBLISHED";
    private static final String TOPIC = "risk.decision.fact.v1";

    private final DecisionRequestMapper requestMapper;
    private final OutboxEventMapper outboxMapper;
    private final ObjectMapper objectMapper;

    @Transactional
    public DecisionFactPublishReceipt publish(DecisionFact fact) {
        if (fact == null) throw new IllegalArgumentException("decision fact must not be null");
        fact.validate();
        DecisionRequestEntity existing = findRequest(fact);
        if (existing != null) return recoverOrDuplicate(existing, fact);

        DecisionRequestEntity request = request(fact);
        try {
            requestMapper.insert(request);
        } catch (DuplicateKeyException race) {
            DecisionRequestEntity raced = findRequest(fact);
            if (raced == null) throw race;
            return recoverOrDuplicate(raced, fact);
        }
        fact.setDecisionRequestId(request.getDecisionRequestId());
        fact.validatePublished();
        enqueue(fact);
        return receipt(request, fact, false, false);
    }

    private DecisionFactPublishReceipt recoverOrDuplicate(
            DecisionRequestEntity request, DecisionFact fact) {
        assertSameRequest(request, fact);
        OutboxEventEntity existingOutbox = findRequestOutbox(fact);
        if (existingOutbox != null) {
            if (!Objects.equals(existingOutbox.getAggregateId(), fact.getDecisionId())) {
                throw new DecisionFactConflictException(
                        "requestId is already linked to another decisionId");
            }
            return receipt(request, fact, true, false);
        }
        fact.setDecisionRequestId(request.getDecisionRequestId());
        fact.validatePublished();
        enqueue(fact);
        return receipt(request, fact, true, true);
    }

    private DecisionRequestEntity request(DecisionFact fact) {
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        DecisionRequestEntity request = new DecisionRequestEntity();
        request.setDecisionRequestId(RiskIds.decisionRequestId());
        request.setTenantId(fact.getTenantId());
        request.setWorkspaceId(fact.getWorkspaceId());
        request.setAppId(fact.getAppId());
        request.setEnvironmentId(fact.getEnvironment());
        request.setRequestId(fact.getRequestId());
        request.setEventId(fact.getEventId());
        request.setRequestType("SYNC");
        request.setDecisionMode("SYNC");
        request.setSubjectType("USER");
        request.setSubjectIdHash(hash(fact.getSubjectId()));
        request.setReceivedAt(now);
        request.setIdempotencyCacheHit(false);
        request.setRequestStatus("VALIDATED");
        request.setRowStatus("ACTIVE");
        request.setCreatedAt(now);
        request.setCreatedBy("decision-fact");
        request.setUpdatedAt(now);
        request.setUpdatedBy("decision-fact");
        request.setRowVersion(1L);
        return request;
    }

    private void enqueue(DecisionFact fact) {
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        OutboxEventEntity outbox = new OutboxEventEntity();
        outbox.setOutboxId(RiskIds.outboxId());
        outbox.setTenantId(fact.getTenantId());
        outbox.setAppId(fact.getAppId());
        outbox.setEnvironmentId(fact.getEnvironment());
        outbox.setAggregateType(AGGREGATE_TYPE);
        outbox.setAggregateId(fact.getDecisionId());
        outbox.setEventType(EVENT_TYPE);
        outbox.setEventPayloadJson(json(fact));
        outbox.setEventKey(
                String.join(
                        "|",
                        fact.getTenantId(),
                        fact.getAppId(),
                        fact.getEnvironment(),
                        fact.getDecisionId()));
        outbox.setTopicHint(TOPIC);
        outbox.setStatus("READY");
        outbox.setSendCount(0);
        outbox.setMaxSendCount(10);
        outbox.setNextSendAt(now);
        outbox.setCreatedAt(now);
        outbox.setUpdatedAt(now);
        outbox.setCreatedBy("decision-fact");
        outbox.setUpdatedBy("decision-fact");
        outbox.setRowVersion(1L);
        outbox.setRequestId(fact.getRequestId());
        outboxMapper.insert(outbox);
    }

    private DecisionRequestEntity findRequest(DecisionFact fact) {
        return requestMapper.selectOne(
                new LambdaQueryWrapper<DecisionRequestEntity>()
                        .eq(DecisionRequestEntity::getTenantId, fact.getTenantId())
                        .eq(DecisionRequestEntity::getAppId, fact.getAppId())
                        .eq(DecisionRequestEntity::getEnvironmentId, fact.getEnvironment())
                        .eq(DecisionRequestEntity::getRequestId, fact.getRequestId())
                        .last("LIMIT 1"));
    }

    private OutboxEventEntity findRequestOutbox(DecisionFact fact) {
        return outboxMapper.selectOne(
                new LambdaQueryWrapper<OutboxEventEntity>()
                        .eq(OutboxEventEntity::getTenantId, fact.getTenantId())
                        .eq(OutboxEventEntity::getAggregateType, AGGREGATE_TYPE)
                        .eq(OutboxEventEntity::getEventType, EVENT_TYPE)
                        .eq(OutboxEventEntity::getRequestId, fact.getRequestId())
                        .last("LIMIT 1"));
    }

    private static void assertSameRequest(DecisionRequestEntity request, DecisionFact fact) {
        if (!Objects.equals(request.getWorkspaceId(), fact.getWorkspaceId())
                || !Objects.equals(request.getEventId(), fact.getEventId())) {
            throw new DecisionFactConflictException(
                    "requestId payload does not match the accepted request");
        }
    }

    private static DecisionFactPublishReceipt receipt(
            DecisionRequestEntity request,
            DecisionFact fact,
            boolean duplicate,
            boolean compensated) {
        long acceptedAt = request.getReceivedAt().toInstant(ZoneOffset.UTC).toEpochMilli();
        return new DecisionFactPublishReceipt(
                request.getDecisionRequestId(),
                fact.getRequestId(),
                fact.getDecisionId(),
                duplicate,
                compensated,
                acceptedAt);
    }

    private String json(DecisionFact fact) {
        try {
            return objectMapper.writeValueAsString(fact);
        } catch (JsonProcessingException failure) {
            throw new IllegalArgumentException("decision fact is not serializable", failure);
        }
    }

    private static String hash(String value) {
        try {
            return HexFormat.of()
                    .formatHex(
                            MessageDigest.getInstance("SHA-256")
                                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception failure) {
            throw new IllegalStateException("SHA-256 unavailable", failure);
        }
    }
}
