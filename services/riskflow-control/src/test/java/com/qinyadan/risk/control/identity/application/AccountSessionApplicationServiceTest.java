package com.qinyadan.risk.control.identity.application;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.qinyadan.risk.control.audit.application.AuditLogWriter;
import com.qinyadan.risk.control.identity.infrastructure.IdentitySessionMapper;
import com.qinyadan.risk.platform.context.TenantContext;
import org.junit.jupiter.api.Test;

class AccountSessionApplicationServiceTest {
    private final IdentitySessionMapper sessionMapper = mock(IdentitySessionMapper.class);
    private final AuditLogWriter auditLogWriter = mock(AuditLogWriter.class);
    private final AccountSessionApplicationService service =
            new AccountSessionApplicationService(sessionMapper, auditLogWriter);
    private final TenantContext context =
            TenantContext.fromTrustedClaims("ten_123", "wsp_123", "app_123", "prod", "usr_123");

    @Test
    void refusesToRevokeCurrentSessionThroughDeviceEndpoint() {
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        service.revoke(
                                context, "ses_current", "ses_current", null, "req_1", "trace_1"));
        verify(sessionMapper, never())
                .revokeOwnedSession(
                        anyString(),
                        anyString(),
                        anyString(),
                        anyString(),
                        any(),
                        anyString(),
                        anyString());
    }

    @Test
    void revokesOwnedActiveRemoteSession() {
        when(sessionMapper.revokeOwnedSession(
                        anyString(),
                        anyString(),
                        anyString(),
                        anyString(),
                        any(),
                        anyString(),
                        anyString()))
                .thenReturn(1);
        assertDoesNotThrow(
                () ->
                        service.revoke(
                                context,
                                "ses_current",
                                "ses_remote",
                                "USER_REMOTE_REVOKE",
                                "req_1",
                                "trace_1"));
        verify(auditLogWriter).recordSuccess(any());
    }
}
