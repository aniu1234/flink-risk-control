package com.qinyadan.risk.control.tenant.infrastructure;

import com.qinyadan.risk.contracts.lifecycle.TenantLifecycleCommand;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class TenantLifecycleResourceAdapter {
    private final JdbcTemplate jdbcTemplate;

    public long execute(String stepCode, TenantLifecycleCommand command) {
        return switch (stepCode) {
            case "FREEZE_ENVIRONMENTS" -> freezeEnvironments(command);
            case "SUSPEND_CREDENTIALS" -> suspendCredentials(command);
            case "RESTORE_CREDENTIALS" -> restoreCredentials(command.sourceTaskId(), command);
            case "RESTORE_ENVIRONMENTS" -> restoreEnvironments(command.sourceTaskId(), command);
            case "COMMIT_TENANT_STATUS" ->
                    commitTenantStatus(command.sourceStatus(), command.targetStatus(), command);
            default ->
                    throw new IllegalArgumentException(
                            "unsupported tenant lifecycle step: " + stepCode);
        };
    }

    public void compensate(String stepCode, TenantLifecycleCommand command) {
        if ("RESUME".equals(command.operation())) {
            if ("RESTORE_CREDENTIALS".equals(stepCode))
                reSuspendCredentials(command.sourceTaskId(), command);
            if ("RESTORE_ENVIRONMENTS".equals(stepCode))
                reFreezeEnvironments(command.sourceTaskId(), command);
            if ("COMMIT_TENANT_STATUS".equals(stepCode)) {
                commitTenantStatus(command.targetStatus(), command.sourceStatus(), command);
                if (command.sourceTaskId() != null) {
                    clearRestored(
                            command.sourceTaskId(),
                            command.tenantId(),
                            "TENANT",
                            command.tenantId(),
                            command);
                }
            }
            return;
        }
        if ("SUSPEND_CREDENTIALS".equals(stepCode)) restoreCredentials(command.taskId(), command);
        if ("FREEZE_ENVIRONMENTS".equals(stepCode)) restoreEnvironments(command.taskId(), command);
        if ("COMMIT_TENANT_STATUS".equals(stepCode)) {
            commitTenantStatus(command.targetStatus(), command.sourceStatus(), command);
        }
    }

    private long freezeEnvironments(TenantLifecycleCommand command) {
        if ("PAUSED".equals(command.sourceStatus())) return 0;
        snapshot(
                command,
                "TENANT",
                new ResourceState(command.tenantId(), command.sourceStatus(), null));
        List<ResourceState> resources =
                jdbcTemplate.query(
                        """
                SELECT environment_id, status, maintenance_mode
                  FROM app_environment
                 WHERE tenant_id = ? AND row_status = 'ACTIVE'
                """,
                        (rs, rowNum) ->
                                new ResourceState(
                                        rs.getString(1), rs.getString(2), rs.getBoolean(3)),
                        command.tenantId());
        resources.forEach(resource -> snapshot(command, "ENVIRONMENT", resource));
        return jdbcTemplate.update(
                """
                UPDATE app_environment
                   SET status = 'MAINTENANCE', maintenance_mode = 1, updated_at = ?, updated_by = ?,
                       row_version = row_version + 1, request_id = ?, trace_id = ?
                 WHERE tenant_id = ? AND row_status = 'ACTIVE'
                """,
                LocalDateTime.now(),
                command.operatorId(),
                command.requestId(),
                command.traceId(),
                command.tenantId());
    }

    private long suspendCredentials(TenantLifecycleCommand command) {
        if ("PAUSED".equals(command.sourceStatus())) return 0;
        List<ResourceState> resources =
                jdbcTemplate.query(
                        """
                SELECT credential_id, status, NULL
                  FROM api_credential
                 WHERE tenant_id = ? AND row_status = 'ACTIVE' AND status = 'ACTIVE'
                """,
                        (rs, rowNum) -> new ResourceState(rs.getString(1), rs.getString(2), null),
                        command.tenantId());
        resources.forEach(resource -> snapshot(command, "CREDENTIAL", resource));
        return jdbcTemplate.update(
                """
                UPDATE api_credential
                   SET status = 'SUSPENDED', disabled_at = ?, disabled_by = ?, updated_at = ?, updated_by = ?,
                       row_version = row_version + 1, request_id = ?, trace_id = ?
                 WHERE tenant_id = ? AND row_status = 'ACTIVE' AND status = 'ACTIVE'
                """,
                LocalDateTime.now(),
                command.operatorId(),
                LocalDateTime.now(),
                command.operatorId(),
                command.requestId(),
                command.traceId(),
                command.tenantId());
    }

    private long restoreCredentials(String sourceTaskId, TenantLifecycleCommand command) {
        if ((sourceTaskId == null || sourceTaskId.isBlank())
                && "RESTRICTED".equals(command.sourceStatus())) return 0;
        requireSourceTask(sourceTaskId);
        List<ResourceState> resources =
                snapshots(sourceTaskId, command.tenantId(), "CREDENTIAL", false);
        long affected = 0;
        for (ResourceState resource : resources) {
            affected +=
                    jdbcTemplate.update(
                            """
                    UPDATE api_credential
                       SET status = ?, disabled_at = NULL, disabled_by = NULL, updated_at = ?, updated_by = ?,
                           row_version = row_version + 1, request_id = ?, trace_id = ?
                     WHERE tenant_id = ? AND credential_id = ? AND row_status = 'ACTIVE' AND status = 'SUSPENDED'
                    """,
                            resource.status(),
                            LocalDateTime.now(),
                            command.operatorId(),
                            command.requestId(),
                            command.traceId(),
                            command.tenantId(),
                            resource.id());
            markRestored(sourceTaskId, command.tenantId(), "CREDENTIAL", resource.id(), command);
        }
        return affected;
    }

    private long restoreEnvironments(String sourceTaskId, TenantLifecycleCommand command) {
        if ((sourceTaskId == null || sourceTaskId.isBlank())
                && "RESTRICTED".equals(command.sourceStatus())) return 0;
        requireSourceTask(sourceTaskId);
        List<ResourceState> resources =
                snapshots(sourceTaskId, command.tenantId(), "ENVIRONMENT", false);
        long affected = 0;
        for (ResourceState resource : resources) {
            affected +=
                    jdbcTemplate.update(
                            """
                    UPDATE app_environment
                       SET status = ?, maintenance_mode = ?, updated_at = ?, updated_by = ?,
                           row_version = row_version + 1, request_id = ?, trace_id = ?
                     WHERE tenant_id = ? AND environment_id = ? AND row_status = 'ACTIVE'
                    """,
                            resource.status(),
                            resource.flag(),
                            LocalDateTime.now(),
                            command.operatorId(),
                            command.requestId(),
                            command.traceId(),
                            command.tenantId(),
                            resource.id());
            markRestored(sourceTaskId, command.tenantId(), "ENVIRONMENT", resource.id(), command);
        }
        markRestored(sourceTaskId, command.tenantId(), "TENANT", command.tenantId(), command);
        return affected;
    }

    private void reSuspendCredentials(String sourceTaskId, TenantLifecycleCommand command) {
        for (ResourceState resource :
                snapshots(sourceTaskId, command.tenantId(), "CREDENTIAL", true)) {
            jdbcTemplate.update(
                    """
                    UPDATE api_credential SET status = 'SUSPENDED', disabled_at = ?, disabled_by = ?,
                           updated_at = ?, updated_by = ?, row_version = row_version + 1, request_id = ?, trace_id = ?
                     WHERE tenant_id = ? AND credential_id = ? AND row_status = 'ACTIVE'
                    """,
                    LocalDateTime.now(),
                    command.operatorId(),
                    LocalDateTime.now(),
                    command.operatorId(),
                    command.requestId(),
                    command.traceId(),
                    command.tenantId(),
                    resource.id());
            clearRestored(sourceTaskId, command.tenantId(), "CREDENTIAL", resource.id(), command);
        }
    }

    private void reFreezeEnvironments(String sourceTaskId, TenantLifecycleCommand command) {
        for (ResourceState resource :
                snapshots(sourceTaskId, command.tenantId(), "ENVIRONMENT", true)) {
            jdbcTemplate.update(
                    """
                    UPDATE app_environment SET status = 'MAINTENANCE', maintenance_mode = 1,
                           updated_at = ?, updated_by = ?, row_version = row_version + 1, request_id = ?, trace_id = ?
                     WHERE tenant_id = ? AND environment_id = ? AND row_status = 'ACTIVE'
                    """,
                    LocalDateTime.now(),
                    command.operatorId(),
                    command.requestId(),
                    command.traceId(),
                    command.tenantId(),
                    resource.id());
            clearRestored(sourceTaskId, command.tenantId(), "ENVIRONMENT", resource.id(), command);
        }
        clearRestored(sourceTaskId, command.tenantId(), "TENANT", command.tenantId(), command);
    }

    private long commitTenantStatus(
            String sourceStatus, String targetStatus, TenantLifecycleCommand command) {
        return jdbcTemplate.update(
                """
                UPDATE tenant
                   SET status = ?, suspend_reason = ?, updated_at = ?, updated_by = ?, row_version = row_version + 1,
                       request_id = ?, trace_id = ?
                 WHERE tenant_id = ? AND row_status = 'ACTIVE' AND status = ?
                """,
                targetStatus,
                "ACTIVE".equals(targetStatus) ? null : command.reason(),
                LocalDateTime.now(),
                command.operatorId(),
                command.requestId(),
                command.traceId(),
                command.tenantId(),
                sourceStatus);
    }

    private void snapshot(
            TenantLifecycleCommand command, String resourceType, ResourceState resource) {
        jdbcTemplate.update(
                """
                INSERT INTO tenant_lifecycle_resource_snapshot
                    (task_id, tenant_id, resource_type, resource_id, previous_status, previous_flag,
                     restored_at, row_status, created_at, created_by, updated_at, updated_by,
                     row_version, request_id, trace_id)
                VALUES (?, ?, ?, ?, ?, ?, NULL, 'ACTIVE', ?, ?, ?, ?, 1, ?, ?)
                ON DUPLICATE KEY UPDATE updated_at = VALUES(updated_at), updated_by = VALUES(updated_by)
                """,
                command.taskId(),
                command.tenantId(),
                resourceType,
                resource.id(),
                resource.status(),
                resource.flag(),
                LocalDateTime.now(),
                command.operatorId(),
                LocalDateTime.now(),
                command.operatorId(),
                command.requestId(),
                command.traceId());
    }

    private List<ResourceState> snapshots(
            String taskId, String tenantId, String type, boolean restored) {
        return jdbcTemplate.query(
                """
                SELECT resource_id, previous_status, previous_flag
                  FROM tenant_lifecycle_resource_snapshot
                 WHERE task_id = ? AND tenant_id = ? AND resource_type = ? AND row_status = 'ACTIVE'
                   AND restored_at IS %s NULL
                """
                        .formatted(restored ? "NOT" : ""),
                (rs, rowNum) ->
                        new ResourceState(
                                rs.getString(1),
                                rs.getString(2),
                                rs.getObject(3) == null ? null : rs.getBoolean(3)),
                taskId,
                tenantId,
                type);
    }

    private void markRestored(
            String taskId,
            String tenantId,
            String type,
            String resourceId,
            TenantLifecycleCommand command) {
        jdbcTemplate.update(
                """
                UPDATE tenant_lifecycle_resource_snapshot
                   SET restored_at = ?, updated_at = ?, updated_by = ?, row_version = row_version + 1
                 WHERE task_id = ? AND tenant_id = ? AND resource_type = ? AND resource_id = ?
                """,
                LocalDateTime.now(),
                LocalDateTime.now(),
                command.operatorId(),
                taskId,
                tenantId,
                type,
                resourceId);
    }

    private void clearRestored(
            String taskId,
            String tenantId,
            String type,
            String resourceId,
            TenantLifecycleCommand command) {
        jdbcTemplate.update(
                """
                UPDATE tenant_lifecycle_resource_snapshot
                   SET restored_at = NULL, updated_at = ?, updated_by = ?, row_version = row_version + 1
                 WHERE task_id = ? AND tenant_id = ? AND resource_type = ? AND resource_id = ?
                """,
                LocalDateTime.now(),
                command.operatorId(),
                taskId,
                tenantId,
                type,
                resourceId);
    }

    private void requireSourceTask(String sourceTaskId) {
        if (sourceTaskId == null || sourceTaskId.isBlank()) {
            throw new IllegalArgumentException("sourceTaskId is required for resume");
        }
    }

    private record ResourceState(String id, String status, Boolean flag) {}
}
