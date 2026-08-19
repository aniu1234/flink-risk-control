package com.qinyadan.risk.control.tenant.infrastructure;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.qinyadan.risk.contracts.onboarding.ProductionOnboardingCommand;
import com.qinyadan.risk.platform.id.RiskIds;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class ProductionOnboardingResourceAdapter {
    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;

    public ProductionOnboardingResourceAdapter(JdbcTemplate jdbc, ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
    }

    public String assignRoute(ProductionOnboardingCommand command) {
        List<String> assigned =
                jdbc.query(
                        "SELECT resource_route_id FROM app_environment WHERE tenant_id=? AND workspace_id=? "
                                + "AND app_id=? AND environment_id=? AND row_status='ACTIVE' LIMIT 1",
                        (rs, rowNum) -> rs.getString(1),
                        command.tenantId(),
                        command.workspaceId(),
                        command.appId(),
                        command.environmentId());
        if (!assigned.isEmpty() && assigned.get(0) != null && !assigned.get(0).isBlank())
            return assigned.get(0);

        String routeCode = "prod-" + command.taskId();
        List<String> existing =
                jdbc.query(
                        "SELECT resource_route_id FROM resource_route WHERE route_code=? AND row_status='ACTIVE' LIMIT 1",
                        (rs, rowNum) -> rs.getString(1),
                        routeCode);
        String routeId;
        if (existing.isEmpty()) {
            routeId = RiskIds.resourceRouteId();
            jdbc.update(
                    "INSERT INTO resource_route (resource_route_id,route_code,route_name,route_type,"
                            + "isolation_level,scope_type,scope_tenant_id,scope_workspace_id,scope_app_id,"
                            + "scope_environment_id,route_config_json,network_policy_json,is_active,status,row_status,"
                            + "created_at,created_by,updated_at,updated_by,row_version,request_id,trace_id,source_request_id) "
                            + "VALUES (?,?,?,'MIXED','SHARED','ENVIRONMENT',?,?,?,?,?,JSON_OBJECT('managedBy','B5-03',"
                            + "'taskId',?),JSON_OBJECT('defaultDeny',true),1,'ACTIVE','ACTIVE',?,?,?,?,1,?,?,?)",
                    routeId,
                    routeCode,
                    "Production route " + command.appId(),
                    command.tenantId(),
                    command.workspaceId(),
                    command.appId(),
                    command.environmentId(),
                    command.taskId(),
                    Timestamp.valueOf(LocalDateTime.now()),
                    command.operatorId(),
                    Timestamp.valueOf(LocalDateTime.now()),
                    command.operatorId(),
                    command.requestId(),
                    command.traceId(),
                    command.requestId());
        } else {
            routeId = existing.get(0);
        }
        int updated =
                jdbc.update(
                        "UPDATE app_environment SET resource_route_id=?,routing_namespace=?,updated_at=?,"
                                + "updated_by=?,row_version=row_version+1,request_id=?,trace_id=? WHERE tenant_id=? "
                                + "AND workspace_id=? AND app_id=? AND environment_id=? AND row_status='ACTIVE'",
                        routeId,
                        routingNamespace(command),
                        Timestamp.valueOf(LocalDateTime.now()),
                        command.operatorId(),
                        command.requestId(),
                        command.traceId(),
                        command.tenantId(),
                        command.workspaceId(),
                        command.appId(),
                        command.environmentId());
        if (updated != 1) throw new IllegalStateException("production environment not found");
        return routeId;
    }

    public String buildRuntimeProfile(ProductionOnboardingCommand command) {
        List<String> existing =
                jdbc.query(
                        "SELECT runtime_profile_id FROM tenant_runtime_profile WHERE tenant_id=? AND workspace_id=? "
                                + "AND app_id=? AND environment_id=? AND release_id=? AND row_status='ACTIVE' LIMIT 1",
                        (rs, rowNum) -> rs.getString(1),
                        command.tenantId(),
                        command.workspaceId(),
                        command.appId(),
                        command.environmentId(),
                        command.releaseId());
        if (!existing.isEmpty()) return existing.get(0);

        String routeId = requiredRoute(command);
        Long version =
                jdbc.queryForObject(
                        "SELECT COALESCE(MAX(profile_version),0)+1 FROM tenant_runtime_profile WHERE tenant_id=? "
                                + "AND app_id=? AND environment_id=?",
                        Long.class,
                        command.tenantId(),
                        command.appId(),
                        command.environmentId());
        String profileId = RiskIds.runtimeProfileId();
        String config =
                json(
                        Map.of(
                                "schemaVersion", "tenant-runtime-profile.v1",
                                "tenantId", command.tenantId(),
                                "workspaceId", command.workspaceId(),
                                "appId", command.appId(),
                                "environmentId", command.environmentId(),
                                "releaseId", command.releaseId(),
                                "resourceRouteId", routeId));
        LocalDateTime now = LocalDateTime.now();
        jdbc.update(
                "INSERT INTO tenant_runtime_profile (runtime_profile_id,tenant_id,workspace_id,app_id,"
                        + "environment_id,profile_name,profile_version,config_release_id,release_id,resource_route_id,"
                        + "runtime_config_json,runtime_config_hash,expected_instances,actual_instances,status,"
                        + "effective_from,row_status,created_at,created_by,updated_at,updated_by,row_version,request_id,trace_id) "
                        + "VALUES (?,?,?,?,?,?,?,?,?,?,?,?,1,0,'BUILDING',?,'ACTIVE',?,?,?,?,1,?,?)",
                profileId,
                command.tenantId(),
                command.workspaceId(),
                command.appId(),
                command.environmentId(),
                "production-" + command.appId(),
                version,
                command.releaseId(),
                command.releaseId(),
                routeId,
                config,
                sha256(config),
                Timestamp.valueOf(now),
                Timestamp.valueOf(now),
                command.operatorId(),
                Timestamp.valueOf(now),
                command.operatorId(),
                command.requestId(),
                command.traceId());
        return profileId;
    }

    public String releaseStatus(ProductionOnboardingCommand command) {
        List<String> statuses =
                jdbc.query(
                        "SELECT release_status FROM config_release WHERE release_id=? AND tenant_id=? AND workspace_id=? "
                                + "AND app_id=? AND environment_id=? AND row_status='ACTIVE' LIMIT 1",
                        (rs, rowNum) -> rs.getString(1),
                        command.releaseId(),
                        command.tenantId(),
                        command.workspaceId(),
                        command.appId(),
                        command.environmentId());
        if (statuses.isEmpty()) throw new IllegalArgumentException("initial release not found");
        return statuses.get(0);
    }

    public String activate(ProductionOnboardingCommand command) {
        if (!"ACTIVE".equals(releaseStatus(command))) {
            throw new IllegalStateException("runtime ACK is not complete");
        }
        LocalDateTime now = LocalDateTime.now();
        int profiles =
                jdbc.update(
                        "UPDATE tenant_runtime_profile SET status='ACTIVE',actual_instances=expected_instances,"
                                + "applied_at=?,activated_at=?,updated_at=?,updated_by=?,row_version=row_version+1,request_id=?,"
                                + "trace_id=? WHERE tenant_id=? AND workspace_id=? AND app_id=? AND environment_id=? "
                                + "AND release_id=? AND row_status='ACTIVE'",
                        Timestamp.valueOf(now),
                        Timestamp.valueOf(now),
                        Timestamp.valueOf(now),
                        command.operatorId(),
                        command.requestId(),
                        command.traceId(),
                        command.tenantId(),
                        command.workspaceId(),
                        command.appId(),
                        command.environmentId(),
                        command.releaseId());
        if (profiles != 1) throw new IllegalStateException("runtime profile is not ready");
        int environments =
                jdbc.update(
                        "UPDATE app_environment SET status='ONLINE',maintenance_mode=0,updated_at=?,"
                                + "updated_by=?,row_version=row_version+1,request_id=?,trace_id=? WHERE tenant_id=? "
                                + "AND workspace_id=? AND app_id=? AND environment_id=? AND row_status='ACTIVE'",
                        Timestamp.valueOf(now),
                        command.operatorId(),
                        command.requestId(),
                        command.traceId(),
                        command.tenantId(),
                        command.workspaceId(),
                        command.appId(),
                        command.environmentId());
        if (environments != 1) throw new IllegalStateException("production environment not found");
        return command.environmentId();
    }

    public void compensate(ProductionOnboardingCommand command, String stepCode) {
        LocalDateTime now = LocalDateTime.now();
        switch (stepCode) {
            case "OPEN_TRAFFIC" ->
                    jdbc.update(
                            "UPDATE app_environment SET status='OFFLINE',updated_at=?,updated_by=?,row_version=row_version+1 "
                                    + "WHERE tenant_id=? AND app_id=? AND environment_id=? AND row_status='ACTIVE'",
                            Timestamp.valueOf(now),
                            command.operatorId(),
                            command.tenantId(),
                            command.appId(),
                            command.environmentId());
            case "INITIAL_RELEASE" ->
                    jdbc.update(
                            "UPDATE config_release SET release_status='FAILED',updated_at=?,updated_by=?,row_version=row_version+1 "
                                    + "WHERE tenant_id=? AND release_id=? AND release_status='DEPLOYING' AND row_status='ACTIVE'",
                            Timestamp.valueOf(now),
                            command.operatorId(),
                            command.tenantId(),
                            command.releaseId());
            case "RUNTIME_PROFILE" ->
                    jdbc.update(
                            "UPDATE tenant_runtime_profile SET status='ROLLED_BACK',deactivated_at=?,updated_at=?,updated_by=?,"
                                    + "row_version=row_version+1 WHERE tenant_id=? AND app_id=? AND environment_id=? "
                                    + "AND release_id=? AND status IN ('DRAFT','BUILDING','ACTIVE','FAILED') AND row_status='ACTIVE'",
                            Timestamp.valueOf(now),
                            Timestamp.valueOf(now),
                            command.operatorId(),
                            command.tenantId(),
                            command.appId(),
                            command.environmentId(),
                            command.releaseId());
            case "RESOURCE_ROUTING" -> releaseOwnedRoute(command, now);
            case "RUNTIME_ACK" -> {}
            default ->
                    throw new IllegalArgumentException(
                            "unsupported compensation step: " + stepCode);
        }
    }

    private void releaseOwnedRoute(ProductionOnboardingCommand command, LocalDateTime now) {
        String routeCode = "prod-" + command.taskId();
        List<String> routes =
                jdbc.query(
                        "SELECT resource_route_id FROM resource_route WHERE route_code=? AND row_status='ACTIVE' LIMIT 1",
                        (rs, rowNum) -> rs.getString(1),
                        routeCode);
        if (routes.isEmpty()) return;
        String routeId = routes.get(0);
        jdbc.update(
                "UPDATE app_environment SET resource_route_id=NULL,routing_namespace=NULL,updated_at=?,updated_by=?,"
                        + "row_version=row_version+1 WHERE tenant_id=? AND app_id=? AND environment_id=? "
                        + "AND resource_route_id=? AND row_status='ACTIVE'",
                Timestamp.valueOf(now),
                command.operatorId(),
                command.tenantId(),
                command.appId(),
                command.environmentId(),
                routeId);
        jdbc.update(
                "UPDATE resource_route SET is_active=0,status='DISABLED',effective_to=?,updated_at=?,updated_by=?,"
                        + "row_version=row_version+1 WHERE resource_route_id=? AND route_code=? AND row_status='ACTIVE'",
                Timestamp.valueOf(now),
                Timestamp.valueOf(now),
                command.operatorId(),
                routeId,
                routeCode);
    }

    private String requiredRoute(ProductionOnboardingCommand command) {
        List<String> routes =
                jdbc.query(
                        "SELECT resource_route_id FROM app_environment WHERE tenant_id=? AND workspace_id=? AND app_id=? "
                                + "AND environment_id=? AND row_status='ACTIVE' LIMIT 1",
                        (rs, rowNum) -> rs.getString(1),
                        command.tenantId(),
                        command.workspaceId(),
                        command.appId(),
                        command.environmentId());
        if (routes.isEmpty() || routes.get(0) == null)
            throw new IllegalStateException("resource route is not assigned");
        return routes.get(0);
    }

    private static String routingNamespace(ProductionOnboardingCommand command) {
        return "riskflow."
                + command.tenantId()
                + "."
                + command.appId()
                + "."
                + command.environmentId();
    }

    private String json(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("runtime profile cannot be serialized", exception);
        }
    }

    private static String sha256(String value) {
        try {
            byte[] digest =
                    MessageDigest.getInstance("SHA-256")
                            .digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder result = new StringBuilder();
            for (byte item : digest) result.append(String.format("%02x", item));
            return result.toString();
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }
}
