package com.qinyadan.risk.control.identity.application;

import com.qinyadan.risk.control.identity.api.CompleteAccountRecoveryRequest;
import com.qinyadan.risk.control.identity.infrastructure.AccountRecoveryCodeMapper;
import com.qinyadan.risk.control.identity.infrastructure.IdentitySecurityEventRecorder;
import com.qinyadan.risk.control.identity.infrastructure.IdentitySessionMapper;
import com.qinyadan.risk.control.identity.infrastructure.MfaFactorMapper;
import com.qinyadan.risk.control.identity.infrastructure.PlatformUserEntity;
import com.qinyadan.risk.control.identity.infrastructure.PlatformUserMapper;
import com.qinyadan.risk.platform.id.RiskIds;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AccountRecoveryApplicationService {
    private final PlatformUserMapper userMapper;
    private final AccountRecoveryCodeMapper recoveryCodeMapper;
    private final MfaFactorMapper factorMapper;
    private final IdentitySessionMapper sessionMapper;
    private final IdentitySecurityEventRecorder securityEventRecorder;

    @Transactional
    public void complete(CompleteAccountRecoveryRequest request, String requestId, String traceId) {
        String operationId = blank(requestId) ? RiskIds.relationId() : requestId.trim();
        String identifier = normalizeIdentifier(request == null ? null : request.identifier());
        String recoveryCode = normalizeCode(request == null ? null : request.recoveryCode());
        if (identifier == null || recoveryCode == null) {
            securityEventRecorder.accountRecovery(identifier, false, operationId, traceId);
            return;
        }

        PlatformUserEntity user = userMapper.findRecoveryUser(identifier);
        if (user == null) {
            securityEventRecorder.accountRecovery(identifier, false, operationId, traceId);
            return;
        }

        LocalDateTime now = LocalDateTime.now();
        int consumed =
                recoveryCodeMapper.consume(
                        user.getUserId(), hash(recoveryCode), now, operationId, traceId);
        if (consumed != 1) {
            securityEventRecorder.accountRecovery(identifier, false, operationId, traceId);
            return;
        }

        factorMapper.archiveForRecovery(user.getUserId(), now, operationId, traceId);
        sessionMapper.revokeAllForRecovery(user.getUserId(), now, operationId, traceId);
        if (userMapper.recoverAccount(user.getUserId(), now, operationId, traceId) != 1) {
            throw new IllegalStateException("account recovery state changed concurrently");
        }
        securityEventRecorder.accountRecovery(identifier, true, operationId, traceId);
    }

    public static String hashRecoveryCode(String value) {
        return hash(normalizeCode(value));
    }

    private static String hash(String value) {
        try {
            return Base64.getUrlEncoder()
                    .withoutPadding()
                    .encodeToString(
                            MessageDigest.getInstance("SHA-256")
                                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception exception) {
            throw new IllegalStateException("recovery code hashing failed", exception);
        }
    }

    private static String normalizeIdentifier(String value) {
        if (blank(value) || value.length() > 128) return null;
        return value.trim().toLowerCase(Locale.ROOT);
    }

    private static String normalizeCode(String value) {
        if (blank(value) || value.length() > 64) return null;
        return value.trim().toUpperCase(Locale.ROOT);
    }

    private static boolean blank(String value) {
        return value == null || value.isBlank();
    }
}
