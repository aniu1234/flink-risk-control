package com.qinyadan.risk.control.identity.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.qinyadan.risk.control.identity.api.CreateSessionRequest;
import com.qinyadan.risk.control.identity.api.SessionView;
import com.qinyadan.risk.control.identity.infrastructure.IdentitySessionEntity;
import com.qinyadan.risk.control.identity.infrastructure.IdentitySessionMapper;
import com.qinyadan.risk.control.identity.infrastructure.JwtTokenService;
import com.qinyadan.risk.control.identity.infrastructure.PlatformUserEntity;
import com.qinyadan.risk.control.identity.infrastructure.PlatformUserMapper;
import com.qinyadan.risk.control.identity.infrastructure.TenantMemberEntity;
import com.qinyadan.risk.control.identity.infrastructure.TenantMemberMapper;
import com.qinyadan.risk.control.tenant.application.ApplicationApplicationService;
import com.qinyadan.risk.control.tenant.application.EnvironmentApplicationService;
import com.qinyadan.risk.control.tenant.application.WorkspaceApplicationService;
import com.qinyadan.risk.platform.id.RiskIds;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Objects;

@Service
public class IdentitySessionApplicationService {
    private static final long DEFAULT_TTL_SECONDS = 3600;
    private static final long MAX_TTL_SECONDS = 86400;

    private final TenantMemberMapper tenantMemberMapper;
    private final PlatformUserMapper platformUserMapper;
    private final IdentitySessionMapper identitySessionMapper;
    private final WorkspaceApplicationService workspaceApplicationService;
    private final ApplicationApplicationService applicationApplicationService;
    private final EnvironmentApplicationService environmentApplicationService;
    private final JwtTokenService jwtTokenService;

    public IdentitySessionApplicationService(TenantMemberMapper tenantMemberMapper,
                                             PlatformUserMapper platformUserMapper,
                                             IdentitySessionMapper identitySessionMapper,
                                             WorkspaceApplicationService workspaceApplicationService,
                                             ApplicationApplicationService applicationApplicationService,
                                             EnvironmentApplicationService environmentApplicationService,
                                             JwtTokenService jwtTokenService) {
        this.tenantMemberMapper = tenantMemberMapper;
        this.platformUserMapper = platformUserMapper;
        this.identitySessionMapper = identitySessionMapper;
        this.workspaceApplicationService = workspaceApplicationService;
        this.applicationApplicationService = applicationApplicationService;
        this.environmentApplicationService = environmentApplicationService;
        this.jwtTokenService = jwtTokenService;
    }

    @Transactional
    public SessionView create(CreateSessionRequest request, String requestId, String traceId) {
        validate(request);
        TenantMemberEntity member = tenantMemberMapper.selectOne(new LambdaQueryWrapper<TenantMemberEntity>()
                .eq(TenantMemberEntity::getMemberId, request.memberId())
                .eq(TenantMemberEntity::getRowStatus, "ACTIVE")
                .last("LIMIT 1"));
        if (member == null) {
            throw new IllegalArgumentException("member not found");
        }
        if (!Objects.equals(member.getIdentityProvider(), request.identityProvider())
                || !Objects.equals(member.getProviderSubject(), request.providerSubject())) {
            throw new IllegalArgumentException("external identity does not match member binding");
        }
        if (!"ACTIVE".equals(member.getStatus())) {
            throw new IllegalStateException("member must be ACTIVE before a session can be issued");
        }
        if (member.getWorkspaceId() != null && !member.getWorkspaceId().equals(request.workspaceId())) {
            throw new IllegalArgumentException("member is not bound to the requested workspace");
        }

        PlatformUserEntity user = platformUserMapper.selectOne(new LambdaQueryWrapper<PlatformUserEntity>()
                .eq(PlatformUserEntity::getUserId, member.getUserId())
                .eq(PlatformUserEntity::getRowStatus, "ACTIVE")
                .last("LIMIT 1"));
        if (user == null || !"ACTIVE".equals(user.getStatus())) {
            throw new IllegalStateException("platform user is not active");
        }

        workspaceApplicationService.get(member.getTenantId(), request.workspaceId());
        applicationApplicationService.get(member.getTenantId(), request.workspaceId(), request.appId());
        environmentApplicationService.get(member.getTenantId(), request.workspaceId(),
                request.appId(), request.environment());

        long ttl = request.expiresInSeconds() == null ? DEFAULT_TTL_SECONDS : request.expiresInSeconds();
        String purpose = request.sessionPurpose() == null || request.sessionPurpose().isBlank()
                ? "WEB" : request.sessionPurpose().trim();
        JwtTokenService.IssuedToken token = jwtTokenService.issue(
                user.getUserId(), member.getMemberId(), member.getTenantId(),
                request.workspaceId(), request.appId(), request.environment(), ttl);

        LocalDateTime now = LocalDateTime.now();
        IdentitySessionEntity session = new IdentitySessionEntity();
        session.setIdentitySessionId(RiskIds.identitySessionId());
        session.setUserId(user.getUserId());
        session.setTenantId(member.getTenantId());
        session.setMembershipId(member.getMemberId());
        session.setSessionTokenJti(token.jti());
        session.setSessionPurpose(purpose);
        session.setIssuedAt(LocalDateTime.ofInstant(token.issuedAt(), ZoneId.systemDefault()));
        session.setExpiresAt(LocalDateTime.ofInstant(token.expiresAt(), ZoneId.systemDefault()));
        session.setActive(true);
        session.setRowStatus("ACTIVE");
        session.setCreatedAt(now);
        session.setCreatedBy(user.getUserId());
        session.setUpdatedAt(now);
        session.setUpdatedBy(user.getUserId());
        session.setRowVersion(1L);
        session.setRequestId(defaultValue(requestId, RiskIds.requestId()));
        session.setTraceId(defaultValue(traceId, session.getRequestId()));
        identitySessionMapper.insert(session);

        return new SessionView(token.value(), "Bearer", token.jti(), ttl,
                user.getUserId(), member.getMemberId(), member.getTenantId(),
                request.workspaceId(), request.appId(), request.environment());
    }

    @Transactional
    public void revoke(String jti, String operatorId, String requestId, String traceId) {
        if (jti == null || jti.isBlank()) {
            throw new IllegalArgumentException("jti must not be blank");
        }
        IdentitySessionEntity session = identitySessionMapper.selectOne(new LambdaQueryWrapper<IdentitySessionEntity>()
                .eq(IdentitySessionEntity::getSessionTokenJti, jti)
                .eq(IdentitySessionEntity::getActive, true)
                .eq(IdentitySessionEntity::getRowStatus, "ACTIVE")
                .last("LIMIT 1"));
        if (session == null) return;
        LocalDateTime now = LocalDateTime.now();
        session.setActive(false);
        session.setRevokedAt(now);
        session.setUpdatedAt(now);
        session.setUpdatedBy(defaultValue(operatorId, session.getUserId()));
        session.setRequestId(defaultValue(requestId, session.getRequestId()));
        session.setTraceId(defaultValue(traceId, session.getTraceId()));
        identitySessionMapper.updateById(session);
    }

    private static void validate(CreateSessionRequest request) {
        if (request == null) throw new IllegalArgumentException("request must not be null");
        require(request.memberId(), "memberId");
        require(request.workspaceId(), "workspaceId");
        require(request.appId(), "appId");
        require(request.environment(), "environment");
        require(request.identityProvider(), "identityProvider");
        require(request.providerSubject(), "providerSubject");
        if (request.sessionPurpose() != null && !request.sessionPurpose().isBlank()
                && !request.sessionPurpose().matches("WEB|ADMIN_API|SUPPORT_TOOL|EMERGENCY_TOOL")) {
            throw new IllegalArgumentException("sessionPurpose is invalid");
        }
        if (request.expiresInSeconds() != null
                && (request.expiresInSeconds() < 60 || request.expiresInSeconds() > MAX_TTL_SECONDS)) {
            throw new IllegalArgumentException("expiresInSeconds must be between 60 and 86400");
        }
    }

    private static void require(String value, String field) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException(field + " must not be blank");
    }

    private static String defaultValue(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }
}
