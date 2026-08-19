package com.qinyadan.risk.control.riskops.infrastructure;

import com.qinyadan.risk.control.riskops.domain.RiskOperationModels.*;
import com.qinyadan.risk.platform.id.RiskIds;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class RiskOperationRepository {
    private final JdbcTemplate jdbc;

    public RiskOperationRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public DecisionPage listDecisions(
            Scope scope,
            String riskLevel,
            String finalAction,
            String decisionStatus,
            String subjectIdHash,
            LocalDateTime from,
            LocalDateTime to,
            int page,
            int pageSize) {
        StringBuilder where =
                new StringBuilder(
                        " FROM decision_fact WHERE tenant_id=? AND workspace_id=? "
                                + "AND app_id=? AND environment_id=? AND row_status='ACTIVE'");
        List<Object> params = scopeParams(scope);
        append(where, params, "risk_level", riskLevel);
        append(where, params, "final_action", finalAction);
        append(where, params, "decision_status", decisionStatus);
        appendRaw(where, params, "subject_id_hash", subjectIdHash);
        if (from != null) {
            where.append(" AND decided_at>=?");
            params.add(Timestamp.valueOf(from));
        }
        if (to != null) {
            where.append(" AND decided_at<?");
            params.add(Timestamp.valueOf(to));
        }
        Long total = jdbc.queryForObject("SELECT COUNT(*)" + where, Long.class, params.toArray());
        List<Object> queryParams = new ArrayList<>(params);
        queryParams.add(pageSize);
        queryParams.add((page - 1) * pageSize);
        List<Decision> items =
                jdbc.query(
                        "SELECT decision_id,request_id,event_id,subject_type,subject_id_hash,"
                                + "decision_mode,risk_level,risk_score,final_action,decision_status,"
                                + "decision_reason_codes_json,explain_summary_json,snapshot_version,latency_ms,is_fallback,"
                                + "fallback_reason,decided_at"
                                + where
                                + " ORDER BY decided_at DESC LIMIT ? OFFSET ?",
                        decisionMapper(),
                        queryParams.toArray());
        return new DecisionPage(items, total == null ? 0 : total, page, pageSize);
    }

    public Decision requireDecision(Scope scope, String decisionId) {
        List<Decision> values =
                jdbc.query(
                        "SELECT decision_id,request_id,event_id,subject_type,subject_id_hash,"
                                + "decision_mode,risk_level,risk_score,final_action,decision_status,"
                                + "decision_reason_codes_json,explain_summary_json,snapshot_version,latency_ms,is_fallback,"
                                + "fallback_reason,decided_at FROM decision_fact WHERE tenant_id=? AND workspace_id=? "
                                + "AND app_id=? AND environment_id=? AND decision_id=? AND row_status='ACTIVE' LIMIT 1",
                        decisionMapper(),
                        scope.tenantId(),
                        scope.workspaceId(),
                        scope.appId(),
                        scope.environmentId(),
                        decisionId);
        if (values.isEmpty()) throw new IllegalArgumentException("risk decision not found");
        return values.get(0);
    }

    public List<RuleHit> ruleHits(Scope scope, String decisionId) {
        return jdbc.query(
                "SELECT decision_rule_hit_id,rule_id,rule_version_id,rule_code,is_hit,calc_score,"
                        + "score_weight,action,matched_reason_code,reason_detail_json,feature_snapshot_json,"
                        + "evaluation_latency_ms FROM decision_rule_hit WHERE tenant_id=? AND workspace_id=? "
                        + "AND app_id=? AND environment_id=? AND decision_id=? AND row_status='ACTIVE' "
                        + "ORDER BY is_hit DESC,calc_score DESC",
                (rs, rowNum) ->
                        new RuleHit(
                                rs.getString(1),
                                rs.getString(2),
                                rs.getString(3),
                                rs.getString(4),
                                rs.getBoolean(5),
                                rs.getBigDecimal(6),
                                integer(rs, 7),
                                rs.getString(8),
                                rs.getString(9),
                                rs.getString(10),
                                rs.getString(11),
                                integer(rs, 12)),
                scope.tenantId(),
                scope.workspaceId(),
                scope.appId(),
                scope.environmentId(),
                decisionId);
    }

    public List<Disposition> dispositions(Scope scope, String decisionId) {
        return jdbc.query(
                "SELECT disposition_id,executed_action,execution_status,business_result,result_amount,"
                        + "business_order_id,merchant_reference,executed_at,evidence_json,disposition_confidence,"
                        + "is_effective FROM decision_disposition WHERE tenant_id=? AND app_id=? AND environment_id=? "
                        + "AND decision_id=? AND row_status='ACTIVE' ORDER BY created_at DESC",
                dispositionMapper(),
                scope.tenantId(),
                scope.appId(),
                scope.environmentId(),
                decisionId);
    }

    public List<Feedback> feedback(Scope scope, String decisionId, String caseId) {
        String column = decisionId != null ? "decision_id" : "case_id";
        String value = decisionId != null ? decisionId : caseId;
        return jdbc.query(
                "SELECT feedback_id,decision_id,case_id,feedback_type,label,confidence,labeler_user_id,"
                        + "label_source,labeled_at,is_effective,evidence_json FROM manual_feedback WHERE tenant_id=? "
                        + "AND app_id=? AND environment_id=? AND "
                        + column
                        + "=? AND row_status='ACTIVE' "
                        + "ORDER BY labeled_at DESC",
                feedbackMapper(),
                scope.tenantId(),
                scope.appId(),
                scope.environmentId(),
                value);
    }

    public List<Tag> tags(Scope scope, String targetType, String targetId) {
        return jdbc.query(
                "SELECT tag_id,target_type,target_id,tag_name,operator_user_id,created_at "
                        + "FROM risk_operation_tag WHERE tenant_id=? AND app_id=? AND environment_id=? "
                        + "AND target_type=? AND target_id=? AND row_status='ACTIVE' ORDER BY tag_name",
                (rs, rowNum) ->
                        new Tag(
                                rs.getString(1),
                                rs.getString(2),
                                rs.getString(3),
                                rs.getString(4),
                                rs.getString(5),
                                local(rs.getTimestamp(6))),
                scope.tenantId(),
                scope.appId(),
                scope.environmentId(),
                targetType,
                targetId);
    }

    public List<RiskCase> decisionCases(Scope scope, String decisionId) {
        return jdbc.query(
                "SELECT c.case_id,c.case_no,c.case_type,c.subject_type,c.subject_id_hash,c.status,c.priority,"
                        + "c.assigned_to,c.owner_team,c.due_at,c.closed_at,c.sla_breach,c.decision_count,c.hit_rule_count,"
                        + "c.final_decision,c.closing_reason,c.created_at,c.updated_at,c.row_version FROM risk_case c "
                        + "JOIN risk_case_decision_link l ON l.tenant_id=c.tenant_id AND l.case_id=c.case_id "
                        + "AND l.row_status='ACTIVE' WHERE c.tenant_id=? AND c.app_id=? AND c.environment_id=? "
                        + "AND l.decision_id=? AND c.row_status='ACTIVE' ORDER BY c.created_at DESC",
                caseMapper(),
                scope.tenantId(),
                scope.appId(),
                scope.environmentId(),
                decisionId);
    }

    public CasePage listCases(
            Scope scope,
            String status,
            String priority,
            String assignedTo,
            int page,
            int pageSize) {
        StringBuilder where =
                new StringBuilder(
                        " FROM risk_case WHERE tenant_id=? AND app_id=? "
                                + "AND environment_id=? AND row_status='ACTIVE'");
        List<Object> params =
                new ArrayList<>(List.of(scope.tenantId(), scope.appId(), scope.environmentId()));
        append(where, params, "status", status);
        append(where, params, "priority", priority);
        append(where, params, "assigned_to", assignedTo);
        Long total = jdbc.queryForObject("SELECT COUNT(*)" + where, Long.class, params.toArray());
        List<Object> queryParams = new ArrayList<>(params);
        queryParams.add(pageSize);
        queryParams.add((page - 1) * pageSize);
        List<RiskCase> items =
                jdbc.query(
                        "SELECT case_id,case_no,case_type,subject_type,subject_id_hash,status,"
                                + "priority,assigned_to,owner_team,due_at,closed_at,sla_breach,decision_count,hit_rule_count,"
                                + "final_decision,closing_reason,created_at,updated_at,row_version"
                                + where
                                + " ORDER BY updated_at DESC LIMIT ? OFFSET ?",
                        caseMapper(),
                        queryParams.toArray());
        return new CasePage(items, total == null ? 0 : total, page, pageSize);
    }

    public RiskCase requireCase(Scope scope, String caseId) {
        List<RiskCase> values =
                jdbc.query(
                        "SELECT case_id,case_no,case_type,subject_type,subject_id_hash,status,"
                                + "priority,assigned_to,owner_team,due_at,closed_at,sla_breach,decision_count,hit_rule_count,"
                                + "final_decision,closing_reason,created_at,updated_at,row_version FROM risk_case WHERE tenant_id=? "
                                + "AND app_id=? AND environment_id=? AND case_id=? AND row_status='ACTIVE' LIMIT 1",
                        caseMapper(),
                        scope.tenantId(),
                        scope.appId(),
                        scope.environmentId(),
                        caseId);
        if (values.isEmpty()) throw new IllegalArgumentException("risk case not found");
        return values.get(0);
    }

    public List<String> caseDecisionIds(Scope scope, String caseId) {
        return jdbc.query(
                "SELECT decision_id FROM risk_case_decision_link WHERE tenant_id=? AND app_id=? "
                        + "AND environment_id=? AND case_id=? AND row_status='ACTIVE' ORDER BY created_at",
                (rs, rowNum) -> rs.getString(1),
                scope.tenantId(),
                scope.appId(),
                scope.environmentId(),
                caseId);
    }

    public List<CaseTransition> transitions(Scope scope, String caseId) {
        return jdbc.query(
                "SELECT transition_id,from_status,to_status,transition_reason,operator_user_id,occurred_at,"
                        + "next_due_at,evidence_json FROM risk_case_transition WHERE tenant_id=? AND case_id=? "
                        + "AND row_status='ACTIVE' ORDER BY occurred_at",
                (rs, rowNum) ->
                        new CaseTransition(
                                rs.getString(1),
                                rs.getString(2),
                                rs.getString(3),
                                rs.getString(4),
                                rs.getString(5),
                                local(rs.getTimestamp(6)),
                                local(rs.getTimestamp(7)),
                                rs.getString(8)),
                scope.tenantId(),
                caseId);
    }

    public RiskCase createCase(
            Scope scope,
            Decision decision,
            String caseType,
            String priority,
            String assignedTo,
            String ownerTeam,
            LocalDateTime dueAt,
            String reason,
            String operatorId,
            String requestId,
            String traceId) {
        List<RiskCase> existing =
                jdbc.query(
                        "SELECT c.case_id,c.case_no,c.case_type,c.subject_type,c.subject_id_hash,"
                                + "c.status,c.priority,c.assigned_to,c.owner_team,c.due_at,c.closed_at,c.sla_breach,"
                                + "c.decision_count,c.hit_rule_count,c.final_decision,c.closing_reason,c.created_at,c.updated_at,"
                                + "c.row_version "
                                + "FROM risk_case c JOIN risk_case_decision_link l ON l.tenant_id=c.tenant_id AND l.case_id=c.case_id "
                                + "WHERE c.tenant_id=? AND c.source_request_id=? AND l.decision_id=? AND c.row_status='ACTIVE' LIMIT 1",
                        caseMapper(),
                        scope.tenantId(),
                        requestId,
                        decision.decisionId());
        if (!existing.isEmpty()) return existing.get(0);
        String caseId = RiskIds.riskCaseId();
        String status = assignedTo == null || assignedTo.isBlank() ? "OPEN" : "ASSIGNED";
        int hitCount = countHits(scope, decision.decisionId());
        LocalDateTime now = LocalDateTime.now();
        jdbc.update(
                "INSERT INTO risk_case (case_id,tenant_id,app_id,environment_id,case_no,case_type,subject_type,"
                        + "subject_id_hash,status,priority,assigned_to,owner_team,due_at,decision_count,hit_rule_count,"
                        + "row_status,created_at,created_by,updated_at,updated_by,row_version,request_id,trace_id,source_request_id) "
                        + "VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,1,?,'ACTIVE',?,?,?,?,1,?,?,?)",
                caseId,
                scope.tenantId(),
                scope.appId(),
                scope.environmentId(),
                "CASE-" + caseId,
                value(caseType, "FRAUD"),
                decision.subjectType(),
                decision.subjectIdHash(),
                status,
                value(priority, decision.riskLevel()),
                assignedTo,
                ownerTeam,
                timestamp(dueAt),
                hitCount,
                Timestamp.valueOf(now),
                operatorId,
                Timestamp.valueOf(now),
                operatorId,
                requestId,
                traceId,
                requestId);
        jdbc.update(
                "INSERT INTO risk_case_decision_link (link_id,tenant_id,app_id,environment_id,case_id,decision_id,"
                        + "row_status,created_at,created_by,row_version,request_id,trace_id) VALUES (?,?,?,?,?,?,'ACTIVE',?,?,1,?,?)",
                RiskIds.riskCaseDecisionLinkId(),
                scope.tenantId(),
                scope.appId(),
                scope.environmentId(),
                caseId,
                decision.decisionId(),
                Timestamp.valueOf(now),
                operatorId,
                requestId,
                traceId);
        insertTransition(
                scope, caseId, "OPEN", status, reason, operatorId, dueAt, null, requestId, traceId);
        return requireCase(scope, caseId);
    }

    public RiskCase transitionCase(
            Scope scope,
            RiskCase riskCase,
            String toStatus,
            String reason,
            String assignedTo,
            String finalDecision,
            LocalDateTime nextDueAt,
            String evidenceJson,
            String operatorId,
            String requestId,
            String traceId) {
        LocalDateTime now = LocalDateTime.now();
        String effectiveAssignedTo =
                "ASSIGNED".equals(toStatus) ? assignedTo : riskCase.assignedTo();
        int updated =
                jdbc.update(
                        "UPDATE risk_case SET status=?,assigned_to=?,due_at=?,final_decision=?,closing_reason=?,closed_at=?,"
                                + "updated_at=?,updated_by=?,row_version=row_version+1,request_id=?,trace_id=? WHERE tenant_id=? "
                                + "AND app_id=? AND environment_id=? AND case_id=? AND row_version=? AND row_status='ACTIVE'",
                        toStatus,
                        effectiveAssignedTo,
                        timestamp(nextDueAt),
                        finalDecision,
                        "CLOSED".equals(toStatus) ? reason : riskCase.closingReason(),
                        "CLOSED".equals(toStatus) ? Timestamp.valueOf(now) : null,
                        Timestamp.valueOf(now),
                        operatorId,
                        requestId,
                        traceId,
                        scope.tenantId(),
                        scope.appId(),
                        scope.environmentId(),
                        riskCase.caseId(),
                        riskCase.rowVersion());
        if (updated != 1) throw new IllegalStateException("risk case was modified concurrently");
        insertTransition(
                scope,
                riskCase.caseId(),
                riskCase.status(),
                toStatus,
                reason,
                operatorId,
                nextDueAt,
                evidenceJson,
                requestId,
                traceId);
        return requireCase(scope, riskCase.caseId());
    }

    public Feedback createFeedback(
            Scope scope,
            Decision decision,
            String caseId,
            String feedbackType,
            String label,
            BigDecimal confidence,
            String labelSource,
            String evidenceJson,
            String operatorId,
            String requestId,
            String traceId) {
        List<Feedback> existing =
                jdbc.query(
                        "SELECT feedback_id,decision_id,case_id,feedback_type,label,confidence,"
                                + "labeler_user_id,label_source,labeled_at,is_effective,evidence_json FROM manual_feedback "
                                + "WHERE tenant_id=? AND decision_id=? AND request_id=? AND row_status='ACTIVE' LIMIT 1",
                        feedbackMapper(),
                        scope.tenantId(),
                        decision.decisionId(),
                        requestId);
        if (!existing.isEmpty()) return existing.get(0);
        String feedbackId = RiskIds.manualFeedbackId();
        LocalDateTime now = LocalDateTime.now();
        jdbc.update(
                "INSERT INTO manual_feedback (feedback_id,tenant_id,app_id,environment_id,decision_id,case_id,"
                        + "subject_id_hash,feedback_type,label,confidence,labeler_user_id,label_source,labeled_at,"
                        + "is_effective,evidence_json,row_status,created_at,created_by,updated_at,updated_by,row_version,"
                        + "request_id,trace_id) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,1,?,'ACTIVE',?,?,?,?,1,?,?)",
                feedbackId,
                scope.tenantId(),
                scope.appId(),
                scope.environmentId(),
                decision.decisionId(),
                caseId,
                decision.subjectIdHash(),
                feedbackType,
                label,
                confidence,
                operatorId,
                value(labelSource, "BACKOFFICE"),
                Timestamp.valueOf(now),
                evidenceJson,
                Timestamp.valueOf(now),
                operatorId,
                Timestamp.valueOf(now),
                operatorId,
                requestId,
                traceId);
        return feedback(scope, decision.decisionId(), null).stream()
                .filter(item -> feedbackId.equals(item.feedbackId()))
                .findFirst()
                .orElseThrow();
    }

    public Disposition createDisposition(
            Scope scope,
            Decision decision,
            String idempotencyId,
            String sourceSystem,
            String executedAction,
            String executionStatus,
            String businessResult,
            BigDecimal resultAmount,
            String businessOrderId,
            String merchantReference,
            LocalDateTime executedAt,
            String evidenceJson,
            BigDecimal confidence,
            String operatorId,
            String requestId,
            String traceId) {
        List<Disposition> existing =
                jdbc.query(
                        "SELECT disposition_id,executed_action,execution_status,business_result,"
                                + "result_amount,business_order_id,merchant_reference,executed_at,evidence_json,"
                                + "disposition_confidence,is_effective FROM decision_disposition WHERE tenant_id=? "
                                + "AND decision_id=? AND idempotency_id=? AND row_status='ACTIVE' LIMIT 1",
                        dispositionMapper(),
                        scope.tenantId(),
                        decision.decisionId(),
                        idempotencyId);
        if (!existing.isEmpty()) return existing.get(0);
        String dispositionId = RiskIds.decisionDispositionId();
        LocalDateTime now = LocalDateTime.now();
        jdbc.update(
                "INSERT INTO decision_disposition (disposition_id,tenant_id,app_id,environment_id,decision_id,"
                        + "request_id,source_system,executed_action,execution_status,business_result,result_amount,"
                        + "business_order_id,merchant_reference,executed_at,evidence_json,disposition_confidence,"
                        + "is_effective,idempotency_id,row_status,created_at,created_by,updated_at,updated_by,row_version,"
                        + "trace_id,source_request_id) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,1,?,'ACTIVE',?,?,?,?,1,?,?)",
                dispositionId,
                scope.tenantId(),
                scope.appId(),
                scope.environmentId(),
                decision.decisionId(),
                requestId,
                value(sourceSystem, "BUSINESS"),
                executedAction,
                executionStatus,
                businessResult,
                resultAmount,
                businessOrderId,
                merchantReference,
                timestamp(executedAt == null ? now : executedAt),
                evidenceJson,
                confidence,
                idempotencyId,
                Timestamp.valueOf(now),
                operatorId,
                Timestamp.valueOf(now),
                operatorId,
                traceId,
                requestId);
        return dispositions(scope, decision.decisionId()).stream()
                .filter(item -> dispositionId.equals(item.dispositionId()))
                .findFirst()
                .orElseThrow();
    }

    public Tag addTag(
            Scope scope,
            String targetType,
            String targetId,
            String tagName,
            String operatorId,
            String requestId,
            String traceId) {
        List<Tag> existing =
                jdbc.query(
                        "SELECT tag_id,target_type,target_id,tag_name,operator_user_id,created_at "
                                + "FROM risk_operation_tag WHERE tenant_id=? AND target_type=? AND target_id=? AND tag_name=? "
                                + "AND row_status='ACTIVE' LIMIT 1",
                        (rs, rowNum) ->
                                new Tag(
                                        rs.getString(1),
                                        rs.getString(2),
                                        rs.getString(3),
                                        rs.getString(4),
                                        rs.getString(5),
                                        local(rs.getTimestamp(6))),
                        scope.tenantId(),
                        targetType,
                        targetId,
                        tagName);
        if (!existing.isEmpty()) return existing.get(0);
        String tagId = RiskIds.riskOperationTagId();
        LocalDateTime now = LocalDateTime.now();
        jdbc.update(
                "INSERT INTO risk_operation_tag (tag_id,tenant_id,app_id,environment_id,target_type,target_id,"
                        + "tag_name,operator_user_id,row_status,created_at,created_by,updated_at,updated_by,row_version,"
                        + "request_id,trace_id) VALUES (?,?,?,?,?,?,?,?,'ACTIVE',?,?,?,?,1,?,?)",
                tagId,
                scope.tenantId(),
                scope.appId(),
                scope.environmentId(),
                targetType,
                targetId,
                tagName,
                operatorId,
                Timestamp.valueOf(now),
                operatorId,
                Timestamp.valueOf(now),
                operatorId,
                requestId,
                traceId);
        return new Tag(tagId, targetType, targetId, tagName, operatorId, now);
    }

    private void insertTransition(
            Scope scope,
            String caseId,
            String fromStatus,
            String toStatus,
            String reason,
            String operatorId,
            LocalDateTime nextDueAt,
            String evidenceJson,
            String requestId,
            String traceId) {
        LocalDateTime now = LocalDateTime.now();
        jdbc.update(
                "INSERT INTO risk_case_transition (transition_id,tenant_id,case_id,from_status,to_status,"
                        + "transition_reason,operator_user_id,occurred_at,next_due_at,evidence_json,request_id,trace_id,"
                        + "row_status,created_at,created_by,updated_at,updated_by,row_version) "
                        + "VALUES (?,?,?,?,?,?,?,?,?,?,?,?,'ACTIVE',?,?,?,?,1)",
                RiskIds.riskCaseTransitionId(),
                scope.tenantId(),
                caseId,
                fromStatus,
                toStatus,
                reason,
                operatorId,
                Timestamp.valueOf(now),
                timestamp(nextDueAt),
                evidenceJson,
                requestId,
                traceId,
                Timestamp.valueOf(now),
                operatorId,
                Timestamp.valueOf(now),
                operatorId);
    }

    private int countHits(Scope scope, String decisionId) {
        Integer count =
                jdbc.queryForObject(
                        "SELECT COUNT(*) FROM decision_rule_hit WHERE tenant_id=? AND app_id=? "
                                + "AND environment_id=? AND decision_id=? AND is_hit=1 AND row_status='ACTIVE'",
                        Integer.class,
                        scope.tenantId(),
                        scope.appId(),
                        scope.environmentId(),
                        decisionId);
        return count == null ? 0 : count;
    }

    private static RowMapper<Decision> decisionMapper() {
        return (rs, rowNum) ->
                new Decision(
                        rs.getString(1),
                        rs.getString(2),
                        rs.getString(3),
                        rs.getString(4),
                        rs.getString(5),
                        rs.getString(6),
                        rs.getString(7),
                        rs.getBigDecimal(8),
                        rs.getString(9),
                        rs.getString(10),
                        rs.getString(11),
                        rs.getString(12),
                        rs.getObject(13, Long.class),
                        integer(rs, 14),
                        rs.getBoolean(15),
                        rs.getString(16),
                        local(rs.getTimestamp(17)));
    }

    private static RowMapper<Disposition> dispositionMapper() {
        return (rs, rowNum) ->
                new Disposition(
                        rs.getString(1),
                        rs.getString(2),
                        rs.getString(3),
                        rs.getString(4),
                        rs.getBigDecimal(5),
                        rs.getString(6),
                        rs.getString(7),
                        local(rs.getTimestamp(8)),
                        rs.getString(9),
                        rs.getBigDecimal(10),
                        rs.getBoolean(11));
    }

    private static RowMapper<Feedback> feedbackMapper() {
        return (rs, rowNum) ->
                new Feedback(
                        rs.getString(1),
                        rs.getString(2),
                        rs.getString(3),
                        rs.getString(4),
                        rs.getString(5),
                        rs.getBigDecimal(6),
                        rs.getString(7),
                        rs.getString(8),
                        local(rs.getTimestamp(9)),
                        rs.getBoolean(10),
                        rs.getString(11));
    }

    private static RowMapper<RiskCase> caseMapper() {
        return (rs, rowNum) ->
                new RiskCase(
                        rs.getString(1),
                        rs.getString(2),
                        rs.getString(3),
                        rs.getString(4),
                        rs.getString(5),
                        rs.getString(6),
                        rs.getString(7),
                        rs.getString(8),
                        rs.getString(9),
                        local(rs.getTimestamp(10)),
                        local(rs.getTimestamp(11)),
                        rs.getBoolean(12),
                        rs.getInt(13),
                        rs.getInt(14),
                        rs.getString(15),
                        rs.getString(16),
                        local(rs.getTimestamp(17)),
                        local(rs.getTimestamp(18)),
                        rs.getLong(19));
    }

    private static List<Object> scopeParams(Scope scope) {
        return new ArrayList<>(
                List.of(
                        scope.tenantId(),
                        scope.workspaceId(),
                        scope.appId(),
                        scope.environmentId()));
    }

    private static void append(
            StringBuilder where, List<Object> params, String column, String value) {
        if (value != null && !value.isBlank()) {
            where.append(" AND ").append(column).append("=?");
            params.add(value.trim().toUpperCase());
        }
    }

    private static void appendRaw(
            StringBuilder where, List<Object> params, String column, String value) {
        if (value != null && !value.isBlank()) {
            where.append(" AND ").append(column).append("=?");
            params.add(value.trim());
        }
    }

    private static Integer integer(java.sql.ResultSet rs, int index) throws java.sql.SQLException {
        int value = rs.getInt(index);
        return rs.wasNull() ? null : value;
    }

    private static LocalDateTime local(Timestamp value) {
        return value == null ? null : value.toLocalDateTime();
    }

    private static Timestamp timestamp(LocalDateTime value) {
        return value == null ? null : Timestamp.valueOf(value);
    }

    private static String value(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value.trim().toUpperCase();
    }
}
