package com.qinyadan.risk.analytics.infrastructure;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.qinyadan.risk.analytics.api.DecisionSummaryView;
import com.qinyadan.risk.analytics.domain.AnalyticsScope;
import com.qinyadan.risk.contracts.decision.DecisionFact;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.Timestamp;
import java.time.Instant;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class ClickHouseDecisionRepository {
    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;

    public ClickHouseDecisionRepository(JdbcTemplate jdbc, ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
    }

    public void project(DecisionFact fact) throws Exception {
        fact.validate();
        jdbc.update(
                "INSERT INTO riskflow.decision_fact_projection (decision_id,event_id,tenant_id,workspace_id,app_id,environment,subject_id_hash,runtime_profile_version,risk_level,risk_score,action,matched_rule_ids,explanation_json,occurred_at,decided_at,ingested_at) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,now64(3))",
                fact.getDecisionId(),
                fact.getEventId(),
                fact.getTenantId(),
                fact.getWorkspaceId(),
                fact.getAppId(),
                fact.getEnvironment(),
                hash(fact.getSubjectId()),
                fact.getRuntimeProfileVersion(),
                fact.getRiskLevel().name(),
                fact.getRiskScore(),
                fact.getAction(),
                objectMapper.writeValueAsString(fact.getMatchedRuleIds()),
                objectMapper.writeValueAsString(fact.getExplanation()),
                Timestamp.from(Instant.ofEpochMilli(fact.getOccurredAt())),
                Timestamp.from(Instant.ofEpochMilli(fact.getDecidedAt())));
    }

    public DecisionSummaryView summary(AnalyticsScope scope, Instant from, Instant to) {
        if (from == null || to == null || !from.isBefore(to))
            throw new IllegalArgumentException("from must be before to");
        String sql =
                "SELECT count(),countIf(risk_level IN ('HIGH','CRITICAL')),countIf(action='BLOCK'),avg(risk_score) FROM (SELECT decision_id,argMax(risk_level,ingested_at) risk_level,argMax(action,ingested_at) action,argMax(risk_score,ingested_at) risk_score FROM riskflow.decision_fact_projection WHERE tenant_id=? AND workspace_id=? AND app_id=? AND environment=? AND decided_at>=? AND decided_at<? GROUP BY decision_id)";
        return jdbc.queryForObject(
                sql,
                (rs, row) ->
                        new DecisionSummaryView(
                                rs.getLong(1),
                                rs.getLong(2),
                                rs.getLong(3),
                                rs.getObject(4, BigDecimal.class),
                                from,
                                to),
                scope.tenantId(),
                scope.workspaceId(),
                scope.appId(),
                scope.environment(),
                Timestamp.from(from),
                Timestamp.from(to));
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
}
