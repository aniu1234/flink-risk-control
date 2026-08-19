package com.qinyadan.risk.control.credential.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.qinyadan.risk.control.audit.application.AuditCommand;
import com.qinyadan.risk.control.audit.application.AuditLogWriter;
import com.qinyadan.risk.control.credential.api.CreateCredentialRequest;
import com.qinyadan.risk.control.credential.api.CredentialSecretView;
import com.qinyadan.risk.control.credential.api.CredentialView;
import com.qinyadan.risk.control.credential.api.RevokeCredentialRequest;
import com.qinyadan.risk.control.credential.api.RotateCredentialRequest;
import com.qinyadan.risk.control.credential.domain.CredentialScopeCatalog;
import com.qinyadan.risk.control.credential.infrastructure.ApiCredentialEntity;
import com.qinyadan.risk.control.credential.infrastructure.ApiCredentialMapper;
import com.qinyadan.risk.control.credential.infrastructure.ApiCredentialRotationEntity;
import com.qinyadan.risk.control.credential.infrastructure.ApiCredentialRotationMapper;
import com.qinyadan.risk.control.credential.infrastructure.CredentialSecretGenerator;
import com.qinyadan.risk.control.credential.infrastructure.CredentialSecretGenerator.GeneratedSecret;
import com.qinyadan.risk.control.tenant.application.EnvironmentApplicationService;
import com.qinyadan.risk.platform.context.TenantContext;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CredentialApplicationService {
    private static final Set<String> SUPPORTED_TYPES = Set.of("API_KEY", "OAUTH_CLIENT");
    private static final TypeReference<List<String>> STRING_LIST = new TypeReference<>() {};

    private final ApiCredentialMapper credentialMapper;
    private final ApiCredentialRotationMapper rotationMapper;
    private final EnvironmentApplicationService environmentApplicationService;
    private final CredentialSecretGenerator secretGenerator;
    private final AuditLogWriter auditLogWriter;
    private final ObjectMapper objectMapper;

    @Transactional
    public CredentialSecretView create(
            TenantContext context,
            String tenantId,
            String workspaceId,
            String appId,
            String environmentId,
            CreateCredentialRequest request,
            String requestId,
            String traceId) {
        assertScope(context, tenantId, workspaceId, appId, environmentId);
        environmentApplicationService.get(tenantId, workspaceId, appId, environmentId);
        validateCreate(request);
        String effectiveRequestId = require(requestId, "X-Request-Id");
        String effectiveTraceId = defaultValue(traceId, effectiveRequestId);
        auditLogWriter.requireNotProcessed(tenantId, "CREDENTIAL_CREATE", effectiveRequestId);

        LocalDateTime now = LocalDateTime.now();
        int rotateDays = request.rotateIntervalDays() == null ? 90 : request.rotateIntervalDays();
        GeneratedSecret generated = secretGenerator.generate();
        ApiCredentialEntity entity = new ApiCredentialEntity();
        entity.setCredentialId(secretGenerator.credentialId());
        entity.setTenantId(tenantId);
        entity.setWorkspaceId(workspaceId);
        entity.setAppId(appId);
        entity.setEnvironmentId(environmentId);
        entity.setCredentialName(request.credentialName().trim());
        entity.setKeyId(generated.keyId());
        entity.setCredentialType(defaultValue(request.credentialType(), "API_KEY"));
        entity.setSecretHash(generated.secretHash());
        entity.setSecretVersion("1");
        entity.setRateLimitPerMinute(
                request.rateLimitPerMinute() == null ? 6000 : request.rateLimitPerMinute());
        entity.setRateLimitPerHour(
                request.rateLimitPerHour() == null ? 100000 : request.rateLimitPerHour());
        entity.setScopeJson(
                toJson(CredentialScopeCatalog.requireAllowed(normalizeScopes(request.scopes()))));
        entity.setRotateIntervalDays(rotateDays);
        entity.setLastRotatedAt(now);
        entity.setNextRotateAt(now.plusDays(rotateDays));
        entity.setValidFrom(now);
        entity.setValidTo(request.validTo());
        entity.setStatus("ACTIVE");
        entity.setRowStatus("ACTIVE");
        entity.setCreatedAt(now);
        entity.setCreatedBy(context.getSubjectId());
        entity.setUpdatedAt(now);
        entity.setUpdatedBy(context.getSubjectId());
        entity.setRowVersion(1L);
        entity.setRequestId(effectiveRequestId);
        entity.setTraceId(effectiveTraceId);
        entity.setSourceRequestId(effectiveRequestId);
        if (credentialMapper.insert(entity) != 1)
            throw new IllegalStateException("credential was not persisted");

        auditLogWriter.recordSuccess(
                audit(
                        context,
                        entity,
                        "CREDENTIAL_CREATE",
                        201,
                        request.reason(),
                        null,
                        state(entity),
                        effectiveRequestId,
                        effectiveTraceId));
        return new CredentialSecretView(toView(entity), generated.secret(), true);
    }

    @Transactional(readOnly = true)
    public List<CredentialView> list(
            TenantContext context,
            String tenantId,
            String workspaceId,
            String appId,
            String environmentId) {
        assertScope(context, tenantId, workspaceId, appId, environmentId);
        return credentialMapper
                .selectList(scopeQuery(tenantId, workspaceId, appId, environmentId))
                .stream()
                .map(this::toView)
                .toList();
    }

    @Transactional
    public CredentialSecretView rotate(
            TenantContext context,
            String tenantId,
            String workspaceId,
            String appId,
            String environmentId,
            String credentialId,
            RotateCredentialRequest request,
            String requestId,
            String traceId) {
        String reason = require(request == null ? null : request.reason(), "reason");
        String effectiveRequestId = require(requestId, "X-Request-Id");
        String effectiveTraceId = defaultValue(traceId, effectiveRequestId);
        ApiCredentialEntity entity =
                find(context, tenantId, workspaceId, appId, environmentId, credentialId);
        if ("REVOKED".equals(entity.getStatus()) || "EXPIRED".equals(entity.getStatus())) {
            throw new IllegalStateException(
                    "credential cannot be rotated from status: " + entity.getStatus());
        }
        auditLogWriter.requireNotProcessed(tenantId, "CREDENTIAL_ROTATE", effectiveRequestId);

        String beforeState = state(entity);
        String beforeHash = entity.getSecretHash();
        int nextVersion = parseVersion(entity.getSecretVersion()) + 1;
        LocalDateTime now = LocalDateTime.now();
        GeneratedSecret generated = secretGenerator.generate();
        int updated =
                credentialMapper.update(
                        null,
                        new UpdateWrapper<ApiCredentialEntity>()
                                .eq("tenant_id", tenantId)
                                .eq("credential_id", credentialId)
                                .eq("row_version", entity.getRowVersion())
                                .ne("status", "REVOKED")
                                .set("key_id", generated.keyId())
                                .set("secret_hash", generated.secretHash())
                                .set("secret_version", Integer.toString(nextVersion))
                                .set("last_rotated_at", now)
                                .set("next_rotate_at", now.plusDays(entity.getRotateIntervalDays()))
                                .set("status", "ACTIVE")
                                .set("updated_at", now)
                                .set("updated_by", context.getSubjectId())
                                .set("row_version", entity.getRowVersion() + 1)
                                .set("request_id", effectiveRequestId)
                                .set("trace_id", effectiveTraceId));
        if (updated != 1)
            throw new IllegalStateException(
                    "credential changed concurrently; retry with a new request id");
        entity.setKeyId(generated.keyId());
        entity.setSecretHash(generated.secretHash());
        entity.setSecretVersion(Integer.toString(nextVersion));
        entity.setLastRotatedAt(now);
        entity.setNextRotateAt(now.plusDays(entity.getRotateIntervalDays()));
        entity.setStatus("ACTIVE");
        entity.setUpdatedAt(now);
        entity.setUpdatedBy(context.getSubjectId());
        entity.setRowVersion(entity.getRowVersion() + 1);

        ApiCredentialRotationEntity rotation = new ApiCredentialRotationEntity();
        rotation.setRotationId(secretGenerator.rotationId());
        rotation.setTenantId(tenantId);
        rotation.setCredentialId(credentialId);
        rotation.setRotateReason(reason);
        rotation.setSecretBeforeRef("sha256:" + beforeHash);
        rotation.setSecretAfterRef("sha256:" + generated.secretHash());
        rotation.setRotationStatus("SUCCEEDED");
        rotation.setPerformedBy(context.getSubjectId());
        rotation.setRotationAt(now);
        rotation.setNextRotationPlan(entity.getNextRotateAt());
        rotation.setRowStatus("ACTIVE");
        rotation.setCreatedAt(now);
        rotation.setCreatedBy(context.getSubjectId());
        rotation.setUpdatedAt(now);
        rotation.setUpdatedBy(context.getSubjectId());
        rotation.setRowVersion(1L);
        if (rotationMapper.insert(rotation) != 1)
            throw new IllegalStateException("credential rotation was not persisted");

        auditLogWriter.recordSuccess(
                audit(
                        context,
                        entity,
                        "CREDENTIAL_ROTATE",
                        200,
                        reason,
                        beforeState,
                        state(entity),
                        effectiveRequestId,
                        effectiveTraceId));
        return new CredentialSecretView(toView(entity), generated.secret(), true);
    }

    @Transactional
    public CredentialView revoke(
            TenantContext context,
            String tenantId,
            String workspaceId,
            String appId,
            String environmentId,
            String credentialId,
            RevokeCredentialRequest request,
            String requestId,
            String traceId) {
        String reason = require(request == null ? null : request.reason(), "reason");
        String effectiveRequestId = require(requestId, "X-Request-Id");
        String effectiveTraceId = defaultValue(traceId, effectiveRequestId);
        ApiCredentialEntity entity =
                find(context, tenantId, workspaceId, appId, environmentId, credentialId);
        if ("REVOKED".equals(entity.getStatus())) return toView(entity);
        auditLogWriter.requireNotProcessed(tenantId, "CREDENTIAL_REVOKE", effectiveRequestId);

        String beforeState = state(entity);
        LocalDateTime now = LocalDateTime.now();
        int updated =
                credentialMapper.update(
                        null,
                        new UpdateWrapper<ApiCredentialEntity>()
                                .eq("tenant_id", tenantId)
                                .eq("credential_id", credentialId)
                                .eq("row_version", entity.getRowVersion())
                                .ne("status", "REVOKED")
                                .set("status", "REVOKED")
                                .set("disabled_at", now)
                                .set("disabled_by", context.getSubjectId())
                                .set("disable_reason", reason)
                                .set("updated_at", now)
                                .set("updated_by", context.getSubjectId())
                                .set("row_version", entity.getRowVersion() + 1)
                                .set("request_id", effectiveRequestId)
                                .set("trace_id", effectiveTraceId));
        if (updated != 1)
            throw new IllegalStateException(
                    "credential changed concurrently; retry with a new request id");
        entity.setStatus("REVOKED");
        entity.setDisabledAt(now);
        entity.setDisabledBy(context.getSubjectId());
        entity.setDisableReason(reason);
        entity.setUpdatedAt(now);
        entity.setUpdatedBy(context.getSubjectId());
        entity.setRowVersion(entity.getRowVersion() + 1);

        auditLogWriter.recordSuccess(
                audit(
                        context,
                        entity,
                        "CREDENTIAL_REVOKE",
                        200,
                        reason,
                        beforeState,
                        state(entity),
                        effectiveRequestId,
                        effectiveTraceId));
        return toView(entity);
    }

    private ApiCredentialEntity find(
            TenantContext context,
            String tenantId,
            String workspaceId,
            String appId,
            String environmentId,
            String credentialId) {
        assertScope(context, tenantId, workspaceId, appId, environmentId);
        ApiCredentialEntity entity =
                credentialMapper.selectOne(
                        scopeQuery(tenantId, workspaceId, appId, environmentId)
                                .eq(
                                        ApiCredentialEntity::getCredentialId,
                                        require(credentialId, "credentialId"))
                                .last("LIMIT 1"));
        if (entity == null)
            throw new IllegalArgumentException(
                    "credential not found in current scope: " + credentialId);
        return entity;
    }

    private static LambdaQueryWrapper<ApiCredentialEntity> scopeQuery(
            String tenantId, String workspaceId, String appId, String environmentId) {
        return new LambdaQueryWrapper<ApiCredentialEntity>()
                .eq(ApiCredentialEntity::getTenantId, tenantId)
                .eq(ApiCredentialEntity::getWorkspaceId, workspaceId)
                .eq(ApiCredentialEntity::getAppId, appId)
                .eq(ApiCredentialEntity::getEnvironmentId, environmentId)
                .eq(ApiCredentialEntity::getRowStatus, "ACTIVE")
                .orderByDesc(ApiCredentialEntity::getCreatedAt);
    }

    private AuditCommand audit(
            TenantContext context,
            ApiCredentialEntity entity,
            String operation,
            int status,
            String reason,
            String beforeState,
            String afterState,
            String requestId,
            String traceId) {
        String uri =
                "/api/v1/tenants/"
                        + entity.getTenantId()
                        + "/workspaces/"
                        + entity.getWorkspaceId()
                        + "/applications/"
                        + entity.getAppId()
                        + "/environments/"
                        + entity.getEnvironmentId()
                        + "/credentials/"
                        + entity.getCredentialId();
        return new AuditCommand(
                context,
                "API_CREDENTIAL",
                entity.getCredentialId(),
                operation,
                "POST",
                uri,
                status,
                reason,
                beforeState,
                afterState,
                requestId,
                traceId);
    }

    private CredentialView toView(ApiCredentialEntity entity) {
        return new CredentialView(
                entity.getCredentialId(),
                entity.getTenantId(),
                entity.getWorkspaceId(),
                entity.getAppId(),
                entity.getEnvironmentId(),
                entity.getCredentialName(),
                entity.getKeyId(),
                entity.getCredentialType(),
                entity.getSecretVersion(),
                fromJson(entity.getScopeJson()),
                entity.getRateLimitPerMinute(),
                entity.getRateLimitPerHour(),
                entity.getRotateIntervalDays(),
                entity.getLastRotatedAt(),
                entity.getNextRotateAt(),
                entity.getValidFrom(),
                entity.getValidTo(),
                entity.getStatus(),
                entity.getDisabledAt(),
                entity.getDisableReason(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }

    private String toJson(List<String> scopes) {
        try {
            return objectMapper.writeValueAsString(scopes);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("failed to serialize credential scopes", e);
        }
    }

    private List<String> fromJson(String value) {
        if (value == null || value.isBlank()) return List.of();
        try {
            return objectMapper.readValue(value, STRING_LIST);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("failed to deserialize credential scopes", e);
        }
    }

    private static List<String> normalizeScopes(List<String> scopes) {
        if (scopes == null) return List.of();
        return scopes.stream().map(value -> require(value, "scope")).distinct().sorted().toList();
    }

    private static void validateCreate(CreateCredentialRequest request) {
        if (request == null) throw new IllegalArgumentException("request must not be null");
        require(request.credentialName(), "credentialName");
        if (!SUPPORTED_TYPES.contains(defaultValue(request.credentialType(), "API_KEY"))) {
            throw new IllegalArgumentException("credentialType must be API_KEY or OAUTH_CLIENT");
        }
        require(request.reason(), "reason");
        positive(request.rateLimitPerMinute(), "rateLimitPerMinute");
        positive(request.rateLimitPerHour(), "rateLimitPerHour");
        positive(request.rotateIntervalDays(), "rotateIntervalDays");
        if (request.rateLimitPerMinute() != null
                && request.rateLimitPerHour() != null
                && request.rateLimitPerHour() < request.rateLimitPerMinute()) {
            throw new IllegalArgumentException(
                    "rateLimitPerHour must not be lower than rateLimitPerMinute");
        }
        if (request.validTo() != null && !request.validTo().isAfter(LocalDateTime.now())) {
            throw new IllegalArgumentException("validTo must be in the future");
        }
    }

    private static void assertScope(
            TenantContext context,
            String tenantId,
            String workspaceId,
            String appId,
            String environmentId) {
        if (context == null || !context.sameScope(tenantId, workspaceId, appId, environmentId)) {
            throw new IllegalArgumentException(
                    "request scope does not match trusted tenant context");
        }
    }

    private static String state(ApiCredentialEntity entity) {
        return entity.getCredentialId()
                + ":"
                + entity.getStatus()
                + ":"
                + entity.getSecretVersion()
                + ":"
                + entity.getRowVersion();
    }

    private static int parseVersion(String value) {
        try {
            return Integer.parseInt(defaultValue(value, "0"));
        } catch (NumberFormatException e) {
            throw new IllegalStateException("credential secret version is invalid", e);
        }
    }

    private static void positive(Integer value, String field) {
        if (value != null && value <= 0)
            throw new IllegalArgumentException(field + " must be positive");
    }

    private static String require(String value, String field) {
        if (value == null || value.isBlank())
            throw new IllegalArgumentException(field + " must not be blank");
        return value.trim();
    }

    private static String defaultValue(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value.trim();
    }
}
