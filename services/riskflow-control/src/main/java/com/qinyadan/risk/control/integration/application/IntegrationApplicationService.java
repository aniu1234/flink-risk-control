package com.qinyadan.risk.control.integration.application;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.qinyadan.risk.contracts.event.EventEnvelope;
import com.qinyadan.risk.contracts.event.EventIngestCommand;
import com.qinyadan.risk.contracts.event.EventIngestReceipt;
import com.qinyadan.risk.control.eventing.application.EventIngestApplicationService;
import com.qinyadan.risk.control.integration.api.IntegrationViews;
import com.qinyadan.risk.platform.context.TenantContext;
import com.qinyadan.risk.platform.id.RiskIds;
import java.net.URI;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class IntegrationApplicationService {
    private static final TypeReference<Map<String, Object>> MAP = new TypeReference<>() {};
    private static final TypeReference<List<String>> LIST = new TypeReference<>() {};
    private static final Set<String> TYPES = Set.of("KAFKA", "MYSQL_CDC", "OBJECT_STORAGE");
    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;
    private final EventIngestApplicationService eventIngestService;

    public Scope requireScope(
            String tenantId,
            String workspaceId,
            String appId,
            String environmentId,
            TenantContext context) {
        if (context == null || !context.sameScope(tenantId, workspaceId, appId, environmentId))
            throw new IllegalArgumentException("integration scope mismatch");
        return new Scope(tenantId, workspaceId, appId, environmentId, context.getSubjectId());
    }

    @Transactional(readOnly = true)
    public IntegrationViews.AccessStatusView status(Scope s) {
        Map<String, Object> event =
                jdbc.queryForMap(
                        "SELECT MAX(received_at) last_at,MAX(event_type) last_type,COUNT(*) total,"
                                + "SUM(CASE WHEN validation_status IN ('INVALID','REJECTED') THEN 1 ELSE 0 END) errors,"
                                + "COALESCE(AVG(GREATEST(0,TIMESTAMPDIFF(MICROSECOND,event_time,received_at)/1000)),0) latency "
                                + "FROM event_ingest WHERE tenant_id=? AND workspace_id=? AND app_id=? AND environment_id=? "
                                + "AND received_at>=UTC_TIMESTAMP(6)-INTERVAL 24 HOUR AND row_status='ACTIVE'",
                        s.tenantId,
                        s.workspaceId,
                        s.appId,
                        s.environmentId);
        long total = number(event.get("total")), errors = number(event.get("errors"));
        LocalDateTime last = date(event.get("last_at"));
        long hooks =
                count(
                        "SELECT COUNT(*) FROM webhook_endpoint WHERE tenant_id=? AND app_id=? AND environment_id=? AND status='ACTIVE' AND row_status='ACTIVE'",
                        s.tenantId,
                        s.appId,
                        s.environmentId);
        long failed =
                count(
                        "SELECT COUNT(*) FROM webhook_delivery WHERE tenant_id=? AND app_id=? AND environment_id=? AND delivery_status IN ('FAILED','DLQ') AND created_at>=UTC_TIMESTAMP(6)-INTERVAL 24 HOUR AND row_status='ACTIVE'",
                        s.tenantId,
                        s.appId,
                        s.environmentId);
        long connectors =
                count(
                        "SELECT COUNT(*) FROM integration_connector WHERE tenant_id=? AND workspace_id=? AND app_id=? AND environment_id=? AND status='READY' AND row_status='ACTIVE'",
                        s.tenantId,
                        s.workspaceId,
                        s.appId,
                        s.environmentId);
        String route =
                jdbc.query(
                        "SELECT COALESCE(r.status,'MISSING') FROM app_environment e LEFT JOIN resource_route r ON r.resource_route_id=e.resource_route_id WHERE e.tenant_id=? AND e.workspace_id=? AND e.app_id=? AND e.environment_id=? LIMIT 1",
                        rs -> rs.next() ? rs.getString(1) : "MISSING",
                        s.tenantId,
                        s.workspaceId,
                        s.appId,
                        s.environmentId);
        String state = last == null ? "NOT_CONNECTED" : errors > 0 ? "DEGRADED" : "CONNECTED";
        return new IntegrationViews.AccessStatusView(
                state,
                last,
                string(event.get("last_type")),
                total,
                errors,
                total == 0 ? 0 : (double) errors / total,
                decimal(event.get("latency")),
                route,
                hooks,
                failed,
                connectors);
    }

    @Transactional(readOnly = true)
    public IntegrationViews.ManagedChannelView managedChannel(Scope s) {
        List<IntegrationViews.ManagedChannelView> rows =
                jdbc.query(
                        "SELECT r.resource_route_id,r.status,r.isolation_level,e.routing_namespace,r.max_qps,r.route_config_json FROM app_environment e JOIN resource_route r ON r.resource_route_id=e.resource_route_id WHERE e.tenant_id=? AND e.workspace_id=? AND e.app_id=? AND e.environment_id=? AND r.row_status='ACTIVE' LIMIT 1",
                        (rs, row) -> {
                            Map<String, Object> c = map(rs.getString(6));
                            return new IntegrationViews.ManagedChannelView(
                                    rs.getString(1),
                                    value(c, "mode"),
                                    rs.getString(2),
                                    rs.getString(3),
                                    rs.getString(4),
                                    rs.getInt(5),
                                    value(c, "ingressTopic"),
                                    value(c, "decisionFactTopic"),
                                    value(c, "dlqTopic"),
                                    value(c, "redisNamespace"));
                        },
                        s.tenantId,
                        s.workspaceId,
                        s.appId,
                        s.environmentId);
        if (rows.isEmpty())
            throw new IllegalStateException("managed data channel is not provisioned");
        return rows.get(0);
    }

    @Transactional
    public EventIngestReceipt debugEvent(
            Scope s, IntegrationViews.DebugEventRequest r, String requestId, String traceId) {
        if (r == null) throw new IllegalArgumentException("request must not be null");
        EventEnvelope e = new EventEnvelope();
        e.setEventId(blank(r.eventId()) ? RiskIds.eventId() : r.eventId().trim());
        e.setTenantId(s.tenantId);
        e.setWorkspaceId(s.workspaceId);
        e.setAppId(s.appId);
        e.setEnvironment(s.environmentId);
        e.setRequestId(required(requestId, "X-Request-Id"));
        e.setTraceId(traceId);
        e.setSubjectType(defaultValue(r.subjectType(), "USER"));
        e.setSubjectId(required(r.subjectId(), "subjectId"));
        e.setEventType(required(r.eventType(), "eventType").toUpperCase());
        e.setSchemaVersion(defaultValue(r.schemaVersion(), "v1"));
        e.setOccurredAt(r.occurredAt() == null ? System.currentTimeMillis() : r.occurredAt());
        e.setPayload(r.payload() == null ? Map.of() : r.payload());
        return eventIngestService.record(new EventIngestCommand(e, "API"));
    }

    @Transactional(readOnly = true)
    public List<IntegrationViews.WebhookView> webhooks(Scope s) {
        return jdbc.query(
                "SELECT webhook_id,endpoint_name,callback_url,event_filter_json,signature_algorithm,timeout_ms,retry_strategy_json,is_critical,status,created_at FROM webhook_endpoint WHERE tenant_id=? AND app_id=? AND environment_id=? AND row_status='ACTIVE' ORDER BY created_at DESC",
                (rs, row) -> {
                    Object max = map(rs.getString(7)).get("maxRetries");
                    return new IntegrationViews.WebhookView(
                            rs.getString(1),
                            rs.getString(2),
                            rs.getString(3),
                            list(rs.getString(4)),
                            rs.getString(5),
                            rs.getInt(6),
                            max instanceof Number n ? n.intValue() : 12,
                            rs.getBoolean(8),
                            rs.getString(9),
                            rs.getTimestamp(10).toLocalDateTime());
                },
                s.tenantId,
                s.appId,
                s.environmentId);
    }

    @Transactional
    public IntegrationViews.WebhookView createWebhook(
            Scope s, IntegrationViews.WebhookRequest r, String requestId, String traceId) {
        if (r == null) throw new IllegalArgumentException("request must not be null");
        validateUrl(r.callbackUrl());
        String ref = required(r.secretRef(), "secretRef");
        if (!ref.contains("://"))
            throw new IllegalArgumentException("secret must be stored by reference");
        String id = id("whk");
        int retries = r.maxRetries() == null ? 12 : Math.max(0, Math.min(20, r.maxRetries()));
        int timeout = r.timeoutMs() == null ? 3000 : Math.max(500, Math.min(30000, r.timeoutMs()));
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        jdbc.update(
                "INSERT INTO webhook_endpoint (webhook_id,tenant_id,app_id,environment_id,endpoint_name,callback_url,http_method,event_filter_json,secret_ref,signature_algorithm,retry_strategy_json,timeout_ms,is_critical,status,row_status,created_at,created_by,updated_at,updated_by,row_version,request_id,trace_id,source_request_id) VALUES (?,?,?,?,?,?,'POST',?,?,'HMAC_SHA256',?,?,?,'ACTIVE','ACTIVE',?,?,?,?,1,?,?,?)",
                id,
                s.tenantId,
                s.appId,
                s.environmentId,
                required(r.endpointName(), "endpointName"),
                r.callbackUrl().trim(),
                json(r.eventTypes() == null ? List.of("DECISION_COMPLETED") : r.eventTypes()),
                ref,
                json(
                        Map.of(
                                "maxRetries",
                                retries,
                                "strategy",
                                "EXPONENTIAL",
                                "initialDelaySeconds",
                                5)),
                timeout,
                Boolean.TRUE.equals(r.critical()),
                Timestamp.valueOf(now),
                s.actorId,
                Timestamp.valueOf(now),
                s.actorId,
                requestId,
                traceId,
                requestId);
        return findWebhook(s, id);
    }

    @Transactional
    public IntegrationViews.WebhookView webhookAction(Scope s, String id, String action) {
        String status =
                switch (action.toLowerCase()) {
                    case "pause" -> "PAUSED";
                    case "resume" -> "ACTIVE";
                    case "disable" -> "DISABLED";
                    default -> throw new IllegalArgumentException("unsupported webhook action");
                };
        int changed =
                jdbc.update(
                        "UPDATE webhook_endpoint SET status=?,updated_at=UTC_TIMESTAMP(6),updated_by=?,row_version=row_version+1 WHERE webhook_id=? AND tenant_id=? AND app_id=? AND environment_id=? AND row_status='ACTIVE'",
                        status,
                        s.actorId,
                        id,
                        s.tenantId,
                        s.appId,
                        s.environmentId);
        if (changed != 1) throw new IllegalArgumentException("webhook not found");
        return findWebhook(s, id);
    }

    private IntegrationViews.WebhookView findWebhook(Scope s, String id) {
        return webhooks(s).stream().filter(x -> x.webhookId().equals(id)).findFirst().orElseThrow();
    }

    @Transactional(readOnly = true)
    public List<IntegrationViews.DeliveryView> deliveries(Scope s) {
        return jdbc.query(
                "SELECT delivery_id,webhook_id,event_type,decision_id,event_id,retry_count,max_retry_count,response_status_code,delivery_status,next_action,next_retry_at,delivered_at,created_at FROM webhook_delivery WHERE tenant_id=? AND app_id=? AND environment_id=? AND row_status='ACTIVE' ORDER BY created_at DESC LIMIT 100",
                (rs, row) ->
                        new IntegrationViews.DeliveryView(
                                rs.getString(1),
                                rs.getString(2),
                                rs.getString(3),
                                rs.getString(4),
                                rs.getString(5),
                                rs.getInt(6),
                                rs.getInt(7),
                                nullableInt(rs.getObject(8)),
                                rs.getString(9),
                                rs.getString(10),
                                date(rs.getObject(11)),
                                date(rs.getObject(12)),
                                date(rs.getObject(13))),
                s.tenantId,
                s.appId,
                s.environmentId);
    }

    @Transactional
    public IntegrationViews.DeliveryView retryDelivery(Scope s, String id) {
        int changed =
                jdbc.update(
                        "UPDATE webhook_delivery SET delivery_status='SCHEDULED',next_action='WAIT_RETRY',next_retry_at=UTC_TIMESTAMP(6),updated_at=UTC_TIMESTAMP(6),updated_by=?,row_version=row_version+1 WHERE delivery_id=? AND tenant_id=? AND app_id=? AND environment_id=? AND delivery_status IN ('FAILED','DLQ') AND retry_count<max_retry_count AND row_status='ACTIVE'",
                        s.actorId,
                        id,
                        s.tenantId,
                        s.appId,
                        s.environmentId);
        if (changed != 1) throw new IllegalStateException("delivery is not retryable");
        return deliveries(s).stream()
                .filter(x -> x.deliveryId().equals(id))
                .findFirst()
                .orElseThrow();
    }

    @Transactional(readOnly = true)
    public List<IntegrationViews.ConnectorView> connectors(Scope s) {
        return jdbc.query(
                "SELECT connector_id,connector_name,connector_type,direction,config_json,secret_ref,status,last_validation_status,last_validated_at,last_error_code,last_error_message,created_at FROM integration_connector WHERE tenant_id=? AND workspace_id=? AND app_id=? AND environment_id=? AND row_status='ACTIVE' ORDER BY created_at DESC",
                (rs, row) ->
                        new IntegrationViews.ConnectorView(
                                rs.getString(1),
                                rs.getString(2),
                                rs.getString(3),
                                rs.getString(4),
                                map(rs.getString(5)),
                                rs.getString(6),
                                rs.getString(7),
                                rs.getString(8),
                                date(rs.getObject(9)),
                                rs.getString(10),
                                rs.getString(11),
                                date(rs.getObject(12))),
                s.tenantId,
                s.workspaceId,
                s.appId,
                s.environmentId);
    }

    @Transactional
    public IntegrationViews.ConnectorView createConnector(
            Scope s, IntegrationViews.ConnectorRequest r, String requestId, String traceId) {
        if (r == null) throw new IllegalArgumentException("request must not be null");
        String type = required(r.connectorType(), "connectorType").toUpperCase();
        if (!TYPES.contains(type)) throw new IllegalArgumentException("unsupported connectorType");
        Map<String, Object> config = r.config() == null ? Map.of() : r.config();
        rejectSecrets(config);
        String ref = required(r.secretRef(), "secretRef");
        if (!ref.contains("://"))
            throw new IllegalArgumentException("connector secret must be stored by reference");
        String id = id("con");
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        jdbc.update(
                "INSERT INTO integration_connector (connector_id,tenant_id,workspace_id,app_id,environment_id,connector_name,connector_type,direction,config_json,secret_ref,status,last_validation_status,row_status,created_at,created_by,updated_at,updated_by,row_version,request_id,trace_id,source_request_id) VALUES (?,?,?,?,?,?,?,?,?,?,'DRAFT','NOT_VALIDATED','ACTIVE',?,?,?,?,1,?,?,?)",
                id,
                s.tenantId,
                s.workspaceId,
                s.appId,
                s.environmentId,
                required(r.connectorName(), "connectorName"),
                type,
                defaultValue(r.direction(), "SOURCE").toUpperCase(),
                json(config),
                ref,
                Timestamp.valueOf(now),
                s.actorId,
                Timestamp.valueOf(now),
                s.actorId,
                requestId,
                traceId,
                requestId);
        return connectors(s).stream()
                .filter(x -> x.connectorId().equals(id))
                .findFirst()
                .orElseThrow();
    }

    @Transactional
    public IntegrationViews.ConnectorValidationView validateConnector(Scope s, String id) {
        IntegrationViews.ConnectorView c =
                connectors(s).stream()
                        .filter(x -> x.connectorId().equals(id))
                        .findFirst()
                        .orElseThrow();
        List<String> fields =
                switch (c.connectorType()) {
                    case "KAFKA" -> List.of("bootstrapServers", "topics", "securityProtocol");
                    case "MYSQL_CDC" -> List.of("host", "port", "database", "tables");
                    case "OBJECT_STORAGE" -> List.of("endpoint", "bucket", "format");
                    default -> List.of();
                };
        List<String> missing =
                fields.stream()
                        .filter(
                                k ->
                                        !c.config().containsKey(k)
                                                || c.config().get(k) == null
                                                || String.valueOf(c.config().get(k)).isBlank())
                        .toList();
        boolean valid = missing.isEmpty();
        jdbc.update(
                "UPDATE integration_connector SET status=?,last_validation_status=?,last_validated_at=UTC_TIMESTAMP(6),last_error_code=?,last_error_message=?,updated_at=UTC_TIMESTAMP(6),updated_by=?,row_version=row_version+1 WHERE connector_id=? AND tenant_id=? AND workspace_id=? AND app_id=? AND environment_id=? AND row_status='ACTIVE'",
                valid ? "READY" : "ERROR",
                valid ? "CONFIG_VALID" : "CONFIG_INVALID",
                valid ? null : "MISSING_CONFIG",
                valid ? null : "Missing: " + String.join(",", missing),
                s.actorId,
                id,
                s.tenantId,
                s.workspaceId,
                s.appId,
                s.environmentId);
        return new IntegrationViews.ConnectorValidationView(
                id,
                valid,
                missing,
                valid ? "READY" : "ERROR",
                valid ? "配置有效，等待 Connector Runner 执行网络连通测试" : "配置不完整");
    }

    private long count(String sql, Object... args) {
        Long value = jdbc.queryForObject(sql, Long.class, args);
        return value == null ? 0 : value;
    }

    private void validateUrl(String url) {
        URI uri = URI.create(required(url, "callbackUrl"));
        if (!Set.of("http", "https").contains(uri.getScheme()) || uri.getHost() == null)
            throw new IllegalArgumentException("callbackUrl must be absolute HTTP(S)");
        if ("http".equals(uri.getScheme())
                && !Set.of("localhost", "127.0.0.1").contains(uri.getHost()))
            throw new IllegalArgumentException("non-local callback must use HTTPS");
    }

    private void rejectSecrets(Map<String, Object> config) {
        config.keySet()
                .forEach(
                        k -> {
                            String v = k.toLowerCase();
                            if (v.contains("password")
                                    || v.contains("secret")
                                    || v.contains("token")
                                    || v.contains("accesskey"))
                                throw new IllegalArgumentException(
                                        "use secretRef for secret fields");
                        });
    }

    private Map<String, Object> map(String value) {
        if (blank(value)) return Map.of();
        try {
            return objectMapper.readValue(value, MAP);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("invalid stored JSON", e);
        }
    }

    private List<String> list(String value) {
        if (blank(value)) return List.of();
        try {
            return objectMapper.readValue(value, LIST);
        } catch (JsonProcessingException e) {
            return List.of();
        }
    }

    private String json(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("config is not JSON serializable", e);
        }
    }

    private static long number(Object v) {
        return v instanceof Number n ? n.longValue() : 0;
    }

    private static double decimal(Object v) {
        return v instanceof Number n ? n.doubleValue() : 0;
    }

    private static Integer nullableInt(Object v) {
        return v instanceof Number n ? n.intValue() : null;
    }

    private static LocalDateTime date(Object v) {
        if (v instanceof Timestamp t) return t.toLocalDateTime();
        if (v instanceof LocalDateTime t) return t;
        return null;
    }

    private static String string(Object v) {
        return v == null ? null : String.valueOf(v);
    }

    private static String value(Map<String, Object> m, String k) {
        return string(m.get(k));
    }

    private static boolean blank(String v) {
        return v == null || v.isBlank();
    }

    private static String defaultValue(String v, String f) {
        return blank(v) ? f : v.trim();
    }

    private static String required(String v, String f) {
        if (blank(v)) throw new IllegalArgumentException(f + " must not be blank");
        return v.trim();
    }

    private static String id(String p) {
        return p + "_" + UUID.randomUUID().toString().replace("-", "").substring(0, 22);
    }

    public record Scope(
            String tenantId,
            String workspaceId,
            String appId,
            String environmentId,
            String actorId) {}
}
