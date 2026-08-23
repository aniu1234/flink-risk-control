package com.qinyadan.risk.control.audit.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.qinyadan.risk.control.audit.infrastructure.AuditLogEntity;
import com.qinyadan.risk.control.audit.infrastructure.AuditLogMapper;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuditLogWriter {
    private final AuditLogMapper auditLogMapper;
    private final ObjectMapper objectMapper;

    public void requireNotProcessed(String tenantId, String operation, String requestId) {
        Long count =
                auditLogMapper.selectCount(
                        new LambdaQueryWrapper<AuditLogEntity>()
                                .eq(AuditLogEntity::getTenantId, tenantId)
                                .eq(AuditLogEntity::getOperation, operation)
                                .eq(AuditLogEntity::getRequestId, requestId));
        if (count != null && count > 0) {
            throw new IllegalStateException(
                    "request has already been processed; secret cannot be displayed again");
        }
    }

    public void recordSuccess(AuditCommand command) {
        AuditLogEntity entity = new AuditLogEntity();
        entity.setAuditId(opaqueId("aud_", 22));
        entity.setTenantId(command.tenantId());
        entity.setWorkspaceId(command.workspaceId());
        entity.setAppId(command.appId());
        entity.setEnvironmentId(command.environmentId());
        entity.setActorUserId(command.actorUserId());
        entity.setActorType(command.actorType());
        entity.setResourceType(command.resourceType());
        entity.setResourceId(command.resourceId());
        entity.setOperation(command.operation());
        entity.setRequestMethod(command.requestMethod());
        entity.setRequestUri(command.requestUri());
        entity.setHttpStatus(command.httpStatus());
        entity.setResult("SUCCESS");
        entity.setResultCode("OK");
        entity.setResultMessage("operation completed");
        entity.setBeforeSnapshotHash(hashNullable(command.beforeState()));
        entity.setAfterSnapshotHash(hashNullable(command.afterState()));
        entity.setChangeFieldsJson(toJson(Map.of("reason", command.reason())));
        Map<String, String> resourceScope = new LinkedHashMap<>();
        putIfPresent(resourceScope, "tenantId", command.tenantId());
        putIfPresent(resourceScope, "workspaceId", command.workspaceId());
        putIfPresent(resourceScope, "appId", command.appId());
        putIfPresent(resourceScope, "environmentId", command.environmentId());
        entity.setResourceScopeJson(toJson(resourceScope));
        entity.setRequestId(command.requestId());
        entity.setTraceId(command.traceId());
        entity.setCreatedAt(LocalDateTime.now());
        entity.setRowVersion(1L);
        if (auditLogMapper.insert(entity) != 1) {
            throw new IllegalStateException("audit log was not persisted");
        }
    }

    private static void putIfPresent(Map<String, String> target, String key, String value) {
        if (value != null && !value.isBlank()) target.put(key, value);
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("failed to serialize audit metadata", e);
        }
    }

    private static String hashNullable(String value) {
        return value == null ? null : sha256(value);
    }

    private static String sha256(String value) {
        try {
            byte[] digest =
                    MessageDigest.getInstance("SHA-256")
                            .digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is unavailable", e);
        }
    }

    private static String opaqueId(String prefix, int randomLength) {
        String random = UUID.randomUUID().toString().replace("-", "");
        return prefix + random.substring(0, randomLength);
    }
}
