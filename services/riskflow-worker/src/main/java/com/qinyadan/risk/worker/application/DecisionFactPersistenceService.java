package com.qinyadan.risk.worker.application;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.qinyadan.risk.contracts.decision.DecisionFact;
import com.qinyadan.risk.platform.id.RiskIds;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.ZoneOffset;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DecisionFactPersistenceService {
    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;

    public DecisionFactPersistenceService(JdbcTemplate jdbc, ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public PersistOutcome persist(DecisionFact fact, RecordMetadata metadata) {
        fact.validatePublished();
        String inboxId = RiskIds.inboxId();
        int claimed =
                jdbc.update(
                        "INSERT IGNORE INTO inbox_event (inbox_id,tenant_id,topic,partition_id,offset_no,message_key,event_id,event_type,consumer_group,status,consume_count,request_id) VALUES (?,?,?,?,?,?,?,?,?,'PROCESSING',1,?)",
                        inboxId,
                        fact.getTenantId(),
                        metadata.topic(),
                        metadata.partition(),
                        metadata.offset(),
                        metadata.messageKey(),
                        fact.getEventId(),
                        "DecisionFact.v1",
                        metadata.consumerGroup(),
                        fact.getRequestId());
        if (claimed == 0) return PersistOutcome.DUPLICATE;
        Timestamp decidedAt = Timestamp.from(Instant.ofEpochMilli(fact.getDecidedAt()));
        jdbc.update(
                "INSERT IGNORE INTO decision_fact (decision_id,tenant_id,workspace_id,app_id,environment_id,decision_request_id,request_id,event_id,subject_type,subject_id_hash,decision_mode,risk_level,risk_score,final_action,decision_status,explain_summary_json,feature_version,snapshot_version,latency_ms,is_fallback,fallback_reason,decided_at,request_id_dup,row_version) VALUES (?,?,?,?,?,?,?,?, 'USER',?,'SYNC',?,?,?,?,?,?,?,?,?,?,?,?,1)",
                fact.getDecisionId(),
                fact.getTenantId(),
                fact.getWorkspaceId(),
                fact.getAppId(),
                fact.getEnvironment(),
                fact.getDecisionRequestId(),
                fact.getRequestId(),
                fact.getEventId(),
                hash(fact.getSubjectId()),
                fact.getRiskLevel().name(),
                fact.getRiskScore(),
                fact.getAction(),
                fact.isDegraded() ? "DEGRADED" : "DECIDED",
                json(fact.getExplanation()),
                fact.getFeatureVersion(),
                version(fact.getRuntimeProfileVersion()),
                fact.getLatencyMs(),
                fact.isDegraded(),
                fact.getFallbackReason(),
                decidedAt,
                fact.getRequestId());
        Instant decided = Instant.ofEpochMilli(fact.getDecidedAt());
        String period =
                String.format(
                        "%04d-%02d",
                        decided.atZone(ZoneOffset.UTC).getYear(),
                        decided.atZone(ZoneOffset.UTC).getMonthValue());
        jdbc.update(
                "INSERT IGNORE INTO usage_ledger (usage_event_id,tenant_id,workspace_id,app_id,environment_id,billing_period,billing_period_start,billing_period_end,metric_code,aggregation_level,quantity,unit,direction,metric_window_start,metric_window_end,source_type,source_decision_id,source_event_id,happened_at,idempotency_key,request_id,row_status,row_version) VALUES (?,?,?,?,?,?,DATE_FORMAT(?,'%Y-%m-01'),LAST_DAY(?),'decision.sync.request','DAY',1,'COUNT','ADD',?,?, 'DECISION',?,?,?,? ,?,'ACTIVE',1)",
                RiskIds.usageEventId(),
                fact.getTenantId(),
                fact.getWorkspaceId(),
                fact.getAppId(),
                fact.getEnvironment(),
                period,
                decidedAt,
                decidedAt,
                decidedAt,
                decidedAt,
                fact.getDecisionId(),
                fact.getEventId(),
                decidedAt,
                "decision:" + fact.getDecisionId(),
                fact.getRequestId());
        jdbc.update(
                "UPDATE inbox_event SET status='CONSUMED',processed_at=CURRENT_TIMESTAMP(6),updated_at=CURRENT_TIMESTAMP(6) WHERE tenant_id=? AND inbox_id=?",
                fact.getTenantId(),
                inboxId);
        return PersistOutcome.PERSISTED;
    }

    private String json(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("decision explanation is not serializable", e);
        }
    }

    private static Long version(String value) {
        try {
            return Long.parseLong(value);
        } catch (Exception ignored) {
            return null;
        }
    }

    private static String hash(String value) {
        try {
            byte[] bytes =
                    MessageDigest.getInstance("SHA-256")
                            .digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder result = new StringBuilder();
            for (byte item : bytes) result.append(String.format("%02x", item));
            return result.toString();
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    public enum PersistOutcome {
        PERSISTED,
        DUPLICATE
    }

    public record RecordMetadata(
            String topic, int partition, long offset, String messageKey, String consumerGroup) {}
}
