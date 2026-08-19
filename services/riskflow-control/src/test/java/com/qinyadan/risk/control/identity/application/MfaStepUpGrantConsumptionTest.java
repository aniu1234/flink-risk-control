package com.qinyadan.risk.control.identity.application;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.qinyadan.risk.control.identity.infrastructure.AccountRecoveryCodeMapper;
import com.qinyadan.risk.control.identity.infrastructure.MfaFactorMapper;
import com.qinyadan.risk.control.identity.infrastructure.MfaSecretProtector;
import com.qinyadan.risk.control.identity.infrastructure.MfaStepUpGrantMapper;
import com.qinyadan.risk.platform.context.TenantContext;
import org.junit.jupiter.api.Test;

class MfaStepUpGrantConsumptionTest {
    private final MfaFactorMapper factorMapper = mock(MfaFactorMapper.class);
    private final MfaStepUpGrantMapper grantMapper = mock(MfaStepUpGrantMapper.class);
    private final MfaApplicationService service =
            new MfaApplicationService(
                    factorMapper,
                    grantMapper,
                    mock(AccountRecoveryCodeMapper.class),
                    mock(MfaSecretProtector.class),
                    mock(MfaAttemptRecorder.class));
    private final TenantContext context =
            TenantContext.fromTrustedClaims("ten_123", "wsp_123", "app_123", "prod", "usr_123");

    @Test
    void consumesExactlyOneMatchingGrant() {
        when(grantMapper.consume(
                        anyString(), anyString(), anyString(), anyString(), anyString(), any()))
                .thenReturn(1);
        assertDoesNotThrow(
                () -> service.consumeStepUp(context, "ses_123", "TENANT_LIFECYCLE", "proof"));
    }

    @Test
    void rejectsExpiredConsumedOrMismatchedGrant() {
        when(grantMapper.consume(
                        anyString(), anyString(), anyString(), anyString(), anyString(), any()))
                .thenReturn(0);
        assertThrows(
                StepUpRequiredException.class,
                () -> service.consumeStepUp(context, "ses_123", "TENANT_LIFECYCLE", "proof"));
    }
}
