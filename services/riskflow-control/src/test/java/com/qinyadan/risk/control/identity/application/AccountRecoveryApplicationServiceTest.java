package com.qinyadan.risk.control.identity.application;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.qinyadan.risk.control.identity.api.CompleteAccountRecoveryRequest;
import com.qinyadan.risk.control.identity.infrastructure.AccountRecoveryCodeMapper;
import com.qinyadan.risk.control.identity.infrastructure.IdentitySecurityEventRecorder;
import com.qinyadan.risk.control.identity.infrastructure.IdentitySessionMapper;
import com.qinyadan.risk.control.identity.infrastructure.MfaFactorMapper;
import com.qinyadan.risk.control.identity.infrastructure.PlatformUserEntity;
import com.qinyadan.risk.control.identity.infrastructure.PlatformUserMapper;
import org.junit.jupiter.api.Test;

class AccountRecoveryApplicationServiceTest {
    private final PlatformUserMapper userMapper = mock(PlatformUserMapper.class);
    private final AccountRecoveryCodeMapper codeMapper = mock(AccountRecoveryCodeMapper.class);
    private final MfaFactorMapper factorMapper = mock(MfaFactorMapper.class);
    private final IdentitySessionMapper sessionMapper = mock(IdentitySessionMapper.class);
    private final IdentitySecurityEventRecorder recorder =
            mock(IdentitySecurityEventRecorder.class);
    private final AccountRecoveryApplicationService service =
            new AccountRecoveryApplicationService(
                    userMapper, codeMapper, factorMapper, sessionMapper, recorder);

    @Test
    void recoversAccountAndInvalidatesFactorsAndSessionsAfterAtomicConsumption() {
        PlatformUserEntity user = new PlatformUserEntity();
        user.setUserId("usr-1");
        when(userMapper.findRecoveryUser("owner@example.com")).thenReturn(user);
        when(codeMapper.consume(eq("usr-1"), any(), any(), eq("req-1"), eq("trace-1")))
                .thenReturn(1);
        when(userMapper.recoverAccount(eq("usr-1"), any(), eq("req-1"), eq("trace-1")))
                .thenReturn(1);

        service.complete(
                new CompleteAccountRecoveryRequest("Owner@Example.com", "abcd-1234"),
                "req-1",
                "trace-1");

        verify(factorMapper).archiveForRecovery(eq("usr-1"), any(), eq("req-1"), eq("trace-1"));
        verify(sessionMapper).revokeAllForRecovery(eq("usr-1"), any(), eq("req-1"), eq("trace-1"));
        verify(recorder).accountRecovery("owner@example.com", true, "req-1", "trace-1");
    }

    @Test
    void keepsAnonymousResponseAndDoesNotMutateStateForUnknownAccount() {
        when(userMapper.findRecoveryUser("missing@example.com")).thenReturn(null);

        service.complete(
                new CompleteAccountRecoveryRequest("missing@example.com", "abcd-1234"),
                "req-2",
                null);

        verify(codeMapper, never()).consume(any(), any(), any(), any(), any());
        verify(factorMapper, never()).archiveForRecovery(any(), any(), any(), any());
        verify(sessionMapper, never()).revokeAllForRecovery(any(), any(), any(), any());
        verify(recorder).accountRecovery("missing@example.com", false, "req-2", null);
    }
}
