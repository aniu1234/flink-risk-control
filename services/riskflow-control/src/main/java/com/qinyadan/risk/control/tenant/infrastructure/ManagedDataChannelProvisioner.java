package com.qinyadan.risk.control.tenant.infrastructure;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.qinyadan.risk.platform.id.RiskIds;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ManagedDataChannelProvisioner {
    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;

    public ProvisionedRoute provision(
            String tenantId,
            String workspaceId,
            String appId,
            String environmentId,
            Integer maxQps,
            String operatorId,
            String requestId,
            String traceId) {
        List<ProvisionedRoute> existing =
                jdbc.query(
                        "SELECT resource_route_id,route_config_json FROM resource_route WHERE scope_type='ENVIRONMENT' "
                                + "AND scope_tenant_id=? AND scope_workspace_id=? AND scope_app_id=? AND scope_environment_id=? "
                                + "AND is_active=1 AND row_status='ACTIVE' LIMIT 1",
                        (rs, row) ->
                                new ProvisionedRoute(
                                        rs.getString(1),
                                        namespace(tenantId, appId, environmentId),
                                        rs.getString(2)),
                        tenantId,
                        workspaceId,
                        appId,
                        environmentId);
        ProvisionedRoute route =
                existing.isEmpty()
                        ? create(
                                tenantId,
                                workspaceId,
                                appId,
                                environmentId,
                                maxQps,
                                operatorId,
                                requestId,
                                traceId)
                        : existing.get(0);
        jdbc.update(
                "UPDATE app_environment SET resource_route_id=?,routing_namespace=?,updated_at=UTC_TIMESTAMP(6),"
                        + "updated_by=?,row_version=row_version+1,request_id=?,trace_id=? WHERE tenant_id=? "
                        + "AND workspace_id=? AND app_id=? AND environment_id=? AND row_status='ACTIVE'",
                route.resourceRouteId(),
                route.routingNamespace(),
                operatorId,
                requestId,
                traceId,
                tenantId,
                workspaceId,
                appId,
                environmentId);
        return route;
    }

    private ProvisionedRoute create(
            String tenantId,
            String workspaceId,
            String appId,
            String environmentId,
            Integer maxQps,
            String operatorId,
            String requestId,
            String traceId) {
        String routeId = RiskIds.resourceRouteId();
        String namespace = namespace(tenantId, appId, environmentId);
        String config =
                json(
                        Map.of(
                                "schemaVersion",
                                "managed-data-channel.v1",
                                "mode",
                                "MANAGED_SHARED",
                                "ingressTopic",
                                "risk.event.ingest.v1",
                                "decisionFactTopic",
                                "risk.decision.fact.v1",
                                "dlqTopic",
                                "risk.event.dlq.v1",
                                "redisNamespace",
                                namespace,
                                "mysqlPartitionKey",
                                tenantId,
                                "quotaMode",
                                "TENANT_ENTITLEMENT"));
        LocalDateTime now = LocalDateTime.now();
        jdbc.update(
                "INSERT INTO resource_route (resource_route_id,route_code,route_name,route_type,isolation_level,"
                        + "scope_type,scope_tenant_id,scope_workspace_id,scope_app_id,scope_environment_id,kafka_topic_prefix,"
                        + "mysql_instance_id,redis_instance_id,route_config_json,network_policy_json,is_active,max_qps,status,"
                        + "row_status,created_at,created_by,updated_at,updated_by,row_version,request_id,trace_id,source_request_id) "
                        + "VALUES (?,?,?,'MIXED','SHARED','ENVIRONMENT',?,?,?,?,?,'riskflow-managed-mysql',"
                        + "'riskflow-managed-redis',?,JSON_OBJECT('defaultDeny',true),1,?,'ACTIVE','ACTIVE',?,?,?,?,1,?,?,?)",
                routeId,
                "managed-" + environmentId,
                "Managed channel " + appId,
                tenantId,
                workspaceId,
                appId,
                environmentId,
                namespace,
                config,
                maxQps,
                Timestamp.valueOf(now),
                operatorId,
                Timestamp.valueOf(now),
                operatorId,
                requestId,
                traceId,
                requestId);
        return new ProvisionedRoute(routeId, namespace, config);
    }

    private String json(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("managed route cannot be serialized", e);
        }
    }

    private static String namespace(String tenantId, String appId, String environmentId) {
        return "riskflow." + tenantId + "." + appId + "." + environmentId;
    }

    public record ProvisionedRoute(
            String resourceRouteId, String routingNamespace, String routeConfigJson) {}
}
