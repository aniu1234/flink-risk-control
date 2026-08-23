package com.qinyadan.risk.control.audit.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.qinyadan.risk.control.audit.infrastructure.AuditLogEntity;
import com.qinyadan.risk.control.audit.infrastructure.AuditLogMapper;
import com.qinyadan.risk.platform.context.PlatformContext;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class AuditLogWriterTest {
    @Test
    void recordsPlatformActorAgainstTargetTenantWithoutBorrowedScope() {
        AuditLogMapper mapper = mock(AuditLogMapper.class);
        when(mapper.insert(any(AuditLogEntity.class))).thenReturn(1);
        AuditLogWriter writer = new AuditLogWriter(mapper, new ObjectMapper());

        writer.recordSuccess(
                AuditCommand.forPlatform(
                        PlatformContext.fromTrustedClaims("platform-user-1"),
                        "tenant-target",
                        "TENANT",
                        "tenant-target",
                        "TENANT_LIFECYCLE_SUSPEND",
                        "POST",
                        "/api/v1/platform/tenants/tenant-target/lifecycle-tasks",
                        202,
                        "security incident",
                        "{\"status\":\"ACTIVE\"}",
                        "{\"status\":\"SUSPENDED\"}",
                        "request-1",
                        "trace-1"));

        ArgumentCaptor<AuditLogEntity> entity = ArgumentCaptor.forClass(AuditLogEntity.class);
        verify(mapper).insert(entity.capture());
        AuditLogEntity value = entity.getValue();
        assertEquals("PLATFORM", value.getActorType());
        assertEquals("platform-user-1", value.getActorUserId());
        assertEquals("tenant-target", value.getTenantId());
        assertNull(value.getWorkspaceId());
        assertNull(value.getAppId());
        assertNull(value.getEnvironmentId());
        assertTrue(value.getResourceScopeJson().contains("tenant-target"));
        assertTrue(!value.getResourceScopeJson().contains("workspaceId"));
    }
}
