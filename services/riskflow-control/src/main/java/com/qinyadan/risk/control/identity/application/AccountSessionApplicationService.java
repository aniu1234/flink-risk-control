package com.qinyadan.risk.control.identity.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.qinyadan.risk.control.audit.application.AuditCommand;
import com.qinyadan.risk.control.audit.application.AuditLogWriter;
import com.qinyadan.risk.control.identity.api.AccountSessionView;
import com.qinyadan.risk.control.identity.infrastructure.IdentitySessionEntity;
import com.qinyadan.risk.control.identity.infrastructure.IdentitySessionMapper;
import com.qinyadan.risk.platform.context.TenantContext;
import com.qinyadan.risk.platform.id.RiskIds;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AccountSessionApplicationService {
    private final IdentitySessionMapper sessionMapper;
    private final AuditLogWriter auditLogWriter;

    public List<AccountSessionView> list(TenantContext context, String currentSessionId) {
        require(context, currentSessionId);
        return sessionMapper
                .selectList(
                        new LambdaQueryWrapper<IdentitySessionEntity>()
                                .eq(IdentitySessionEntity::getUserId, context.getSubjectId())
                                .eq(IdentitySessionEntity::getRowStatus, "ACTIVE")
                                .orderByDesc(IdentitySessionEntity::getCreatedAt)
                                .last("LIMIT 100"))
                .stream()
                .map(session -> view(session, currentSessionId))
                .toList();
    }

    @Transactional
    public void revoke(
            TenantContext context,
            String currentSessionId,
            String sessionId,
            String reason,
            String requestId,
            String traceId) {
        require(context, currentSessionId);
        if (sessionId == null || sessionId.isBlank())
            throw new IllegalArgumentException("sessionId must not be blank");
        if (sessionId.equals(currentSessionId))
            throw new IllegalArgumentException("current session must use logout");
        String effectiveRequestId =
                requestId == null || requestId.isBlank() ? RiskIds.requestId() : requestId;
        String effectiveReason =
                reason == null || reason.isBlank() ? "REMOTE_DEVICE_REVOKE" : reason.trim();
        auditLogWriter.requireNotProcessed(
                context.getTenantId(), "SESSION_REMOTE_REVOKE", effectiveRequestId);
        int affected =
                sessionMapper.revokeOwnedSession(
                        sessionId,
                        currentSessionId,
                        context.getSubjectId(),
                        effectiveReason,
                        LocalDateTime.now(),
                        effectiveRequestId,
                        traceId == null || traceId.isBlank() ? effectiveRequestId : traceId);
        if (affected != 1) throw new IllegalArgumentException("active account session not found");
        auditLogWriter.recordSuccess(
                new AuditCommand(
                        context,
                        "IDENTITY_SESSION",
                        sessionId,
                        "SESSION_REMOTE_REVOKE",
                        "DELETE",
                        "/api/v1/account/security/sessions/" + sessionId,
                        204,
                        effectiveReason,
                        "{\"active\":true}",
                        "{\"active\":false}",
                        effectiveRequestId,
                        traceId == null || traceId.isBlank() ? effectiveRequestId : traceId));
    }

    private AccountSessionView view(IdentitySessionEntity session, String currentSessionId) {
        return new AccountSessionView(
                session.getIdentitySessionId(),
                session.getTenantId(),
                session.getDeviceName(),
                prefix(session.getDeviceIdHash()),
                prefix(session.getLoginIpHash()),
                session.getSessionPurpose(),
                session.getIdentitySessionId().equals(currentSessionId),
                Boolean.TRUE.equals(session.getActive()),
                session.getCreatedAt(),
                session.getLastSeenAt(),
                session.getExpiresAt(),
                session.getRevokedAt());
    }

    private static String prefix(String value) {
        return value == null ? null : value.substring(0, Math.min(12, value.length()));
    }

    private static void require(TenantContext context, String currentSessionId) {
        if (context == null) throw new IllegalStateException("authenticated context is required");
        if (currentSessionId == null || currentSessionId.isBlank())
            throw new IllegalStateException("identity session is required");
    }
}
