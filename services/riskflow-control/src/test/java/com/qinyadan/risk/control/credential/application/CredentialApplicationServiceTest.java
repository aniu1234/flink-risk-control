package com.qinyadan.risk.control.credential.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.qinyadan.risk.control.audit.application.AuditLogWriter;
import com.qinyadan.risk.control.audit.infrastructure.AuditLogEntity;
import com.qinyadan.risk.control.audit.infrastructure.AuditLogMapper;
import com.qinyadan.risk.control.credential.api.CreateCredentialRequest;
import com.qinyadan.risk.control.credential.api.CredentialSecretView;
import com.qinyadan.risk.control.credential.api.RevokeCredentialRequest;
import com.qinyadan.risk.control.credential.api.RotateCredentialRequest;
import com.qinyadan.risk.control.credential.infrastructure.ApiCredentialEntity;
import com.qinyadan.risk.control.credential.infrastructure.ApiCredentialMapper;
import com.qinyadan.risk.control.credential.infrastructure.ApiCredentialRotationEntity;
import com.qinyadan.risk.control.credential.infrastructure.ApiCredentialRotationMapper;
import com.qinyadan.risk.control.credential.infrastructure.CredentialSecretGenerator;
import com.qinyadan.risk.control.tenant.application.EnvironmentApplicationService;
import com.qinyadan.risk.platform.context.TenantContext;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class CredentialApplicationServiceTest {
    private final ApiCredentialMapper credentialMapper = mock(ApiCredentialMapper.class);
    private final ApiCredentialRotationMapper rotationMapper =
            mock(ApiCredentialRotationMapper.class);
    private final EnvironmentApplicationService environmentService =
            mock(EnvironmentApplicationService.class);
    private final AuditLogMapper auditMapper = mock(AuditLogMapper.class);
    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();
    private final CredentialSecretGenerator secretGenerator = new CredentialSecretGenerator();
    private final CredentialApplicationService service =
            new CredentialApplicationService(
                    credentialMapper,
                    rotationMapper,
                    environmentService,
                    secretGenerator,
                    new AuditLogWriter(auditMapper, objectMapper),
                    objectMapper);
    private final TenantContext context =
            TenantContext.fromTrustedClaims(
                    "tenant-1", "workspace-1", "app-1", "environment-1", "user-1");

    @Test
    @SuppressWarnings("unchecked")
    void createDisplaysSecretOnceButPersistsOnlyHashAndAudit() {
        when(auditMapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(0L);
        when(credentialMapper.insert(any(ApiCredentialEntity.class))).thenReturn(1);
        when(auditMapper.insert(any(AuditLogEntity.class))).thenReturn(1);

        CredentialSecretView result =
                service.create(
                        context,
                        "tenant-1",
                        "workspace-1",
                        "app-1",
                        "environment-1",
                        new CreateCredentialRequest(
                                "decision-sdk",
                                "API_KEY",
                                List.of("decision.evaluate"),
                                100,
                                1000,
                                30,
                                null,
                                "initial integration"),
                        "request-create",
                        "trace-create");

        ArgumentCaptor<ApiCredentialEntity> credential =
                ArgumentCaptor.forClass(ApiCredentialEntity.class);
        verify(credentialMapper).insert(credential.capture());
        assertNotNull(result.clientSecret());
        assertTrue(result.displayOnce());
        assertNotEquals(result.clientSecret(), credential.getValue().getSecretHash());
        assertEquals(
                secretGenerator.hash(result.clientSecret()), credential.getValue().getSecretHash());
        assertFalse(objectMapper.valueToTree(result.credential()).has("clientSecret"));

        ArgumentCaptor<AuditLogEntity> audit = ArgumentCaptor.forClass(AuditLogEntity.class);
        verify(auditMapper).insert(audit.capture());
        assertEquals("CREDENTIAL_CREATE", audit.getValue().getOperation());
        assertFalse(audit.getValue().getChangeFieldsJson().contains(result.clientSecret()));
    }

    @Test
    @SuppressWarnings("unchecked")
    void rotateReplacesHashAndWritesRotationAndAudit() {
        ApiCredentialEntity existing = credential("ACTIVE", "1", 1L);
        when(credentialMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(existing);
        when(auditMapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(0L);
        when(credentialMapper.update(isNull(), any(UpdateWrapper.class))).thenReturn(1);
        when(rotationMapper.insert(any(ApiCredentialRotationEntity.class))).thenReturn(1);
        when(auditMapper.insert(any(AuditLogEntity.class))).thenReturn(1);

        String oldHash = existing.getSecretHash();
        CredentialSecretView result =
                service.rotate(
                        context,
                        "tenant-1",
                        "workspace-1",
                        "app-1",
                        "environment-1",
                        "credential-1",
                        new RotateCredentialRequest("scheduled rotation"),
                        "request-rotate",
                        "trace-rotate");

        assertEquals("2", result.credential().secretVersion());
        assertNotEquals(oldHash, secretGenerator.hash(result.clientSecret()));
        verify(rotationMapper).insert(any(ApiCredentialRotationEntity.class));
        ArgumentCaptor<AuditLogEntity> audit = ArgumentCaptor.forClass(AuditLogEntity.class);
        verify(auditMapper).insert(audit.capture());
        assertEquals("CREDENTIAL_ROTATE", audit.getValue().getOperation());
    }

    @Test
    @SuppressWarnings("unchecked")
    void revokeIsAuditedAndScopeMismatchIsRejected() {
        ApiCredentialEntity existing = credential("ACTIVE", "2", 3L);
        when(credentialMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(existing);
        when(auditMapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(0L);
        when(credentialMapper.update(isNull(), any(UpdateWrapper.class))).thenReturn(1);
        when(auditMapper.insert(any(AuditLogEntity.class))).thenReturn(1);

        var result =
                service.revoke(
                        context,
                        "tenant-1",
                        "workspace-1",
                        "app-1",
                        "environment-1",
                        "credential-1",
                        new RevokeCredentialRequest("integration retired"),
                        "request-revoke",
                        "trace-revoke");

        assertEquals("REVOKED", result.status());
        ArgumentCaptor<AuditLogEntity> audit = ArgumentCaptor.forClass(AuditLogEntity.class);
        verify(auditMapper).insert(audit.capture());
        assertEquals("CREDENTIAL_REVOKE", audit.getValue().getOperation());
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        service.list(
                                context, "tenant-other", "workspace-1", "app-1", "environment-1"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void repeatedSensitiveRequestDoesNotGenerateAnotherSecret() {
        when(auditMapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(1L);
        assertThrows(
                IllegalStateException.class,
                () ->
                        service.create(
                                context,
                                "tenant-1",
                                "workspace-1",
                                "app-1",
                                "environment-1",
                                new CreateCredentialRequest(
                                        "duplicate",
                                        "API_KEY",
                                        List.of(),
                                        null,
                                        null,
                                        null,
                                        null,
                                        "retry"),
                                "request-duplicate",
                                null));
    }

    private ApiCredentialEntity credential(String status, String version, long rowVersion) {
        ApiCredentialEntity value = new ApiCredentialEntity();
        value.setCredentialId("credential-1");
        value.setTenantId("tenant-1");
        value.setWorkspaceId("workspace-1");
        value.setAppId("app-1");
        value.setEnvironmentId("environment-1");
        value.setCredentialName("decision-sdk");
        value.setKeyId("rfk_old");
        value.setCredentialType("API_KEY");
        value.setSecretHash(secretGenerator.hash("old-secret"));
        value.setSecretVersion(version);
        value.setScopeJson("[]");
        value.setRateLimitPerMinute(100);
        value.setRateLimitPerHour(1000);
        value.setRotateIntervalDays(30);
        value.setStatus(status);
        value.setRowStatus("ACTIVE");
        value.setRowVersion(rowVersion);
        return value;
    }
}
