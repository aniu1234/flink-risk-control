package com.qinyadan.risk.control.identity.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.qinyadan.risk.control.identity.api.CreateSessionRequest;
import com.qinyadan.risk.control.identity.api.RefreshSessionRequest;
import com.qinyadan.risk.control.identity.api.SessionView;
import com.qinyadan.risk.control.identity.infrastructure.IdentitySessionEntity;
import com.qinyadan.risk.control.identity.infrastructure.IdentitySessionMapper;
import com.qinyadan.risk.control.identity.infrastructure.JwtTokenService;
import com.qinyadan.risk.control.identity.infrastructure.PlatformUserEntity;
import com.qinyadan.risk.control.identity.infrastructure.PlatformUserMapper;
import com.qinyadan.risk.control.identity.infrastructure.RefreshTokenService;
import com.qinyadan.risk.control.identity.infrastructure.TenantMemberEntity;
import com.qinyadan.risk.control.identity.infrastructure.TenantMemberMapper;
import com.qinyadan.risk.control.tenant.application.ApplicationApplicationService;
import com.qinyadan.risk.control.tenant.application.EnvironmentApplicationService;
import com.qinyadan.risk.control.tenant.application.WorkspaceApplicationService;
import com.qinyadan.risk.platform.id.RiskIds;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class IdentitySessionApplicationService {
    private static final long DEFAULT_ACCESS_TTL_SECONDS = 3600;
    private static final long MAX_ACCESS_TTL_SECONDS = 86400;
    private static final long REFRESH_TTL_SECONDS = 30L * 24 * 60 * 60;

    private final TenantMemberMapper tenantMemberMapper;
    private final PlatformUserMapper platformUserMapper;
    private final IdentitySessionMapper identitySessionMapper;
    private final WorkspaceApplicationService workspaceApplicationService;
    private final ApplicationApplicationService applicationApplicationService;
    private final EnvironmentApplicationService environmentApplicationService;
    private final JwtTokenService jwtTokenService;
    private final RefreshTokenService refreshTokenService;

    @Transactional
    public SessionView create(CreateSessionRequest request, String requestId, String traceId) {
        return create(request, requestId, traceId, SessionClientMetadata.unknown());
    }

    @Transactional
    public SessionView create(
            CreateSessionRequest request,
            String requestId,
            String traceId,
            SessionClientMetadata metadata) {
        validate(request);
        String purpose = normalizePurpose(request.sessionPurpose());
        boolean platformSession = "PLATFORM_ADMIN".equals(purpose);
        TenantMemberEntity member = activeMember(request.memberId());
        if (!Objects.equals(member.getIdentityProvider(), request.identityProvider())
                || !Objects.equals(member.getProviderSubject(), request.providerSubject())) {
            throw new IllegalArgumentException("external identity does not match member binding");
        }
        if (!platformSession
                && member.getWorkspaceId() != null
                && !member.getWorkspaceId().equals(request.workspaceId())) {
            throw new IllegalArgumentException("member is not bound to the requested workspace");
        }
        PlatformUserEntity user = activeUser(member.getUserId());
        assertPlatformRoleIfRequired(user.getUserId(), purpose);
        if (!platformSession) {
            requireTenantScope(request.workspaceId(), request.appId(), request.environment());
            validateScope(
                    member.getTenantId(),
                    request.workspaceId(),
                    request.appId(),
                    request.environment());
        }

        long accessTtl =
                request.expiresInSeconds() == null
                        ? DEFAULT_ACCESS_TTL_SECONDS
                        : request.expiresInSeconds();
        JwtTokenService.IssuedToken accessToken =
                issueAccessToken(
                        user,
                        member,
                        request.workspaceId(),
                        request.appId(),
                        request.environment(),
                        purpose,
                        accessTtl);
        RefreshTokenService.IssuedRefreshToken refreshToken = refreshTokenService.issue();

        LocalDateTime now = LocalDateTime.now();
        IdentitySessionEntity session = new IdentitySessionEntity();
        session.setIdentitySessionId(RiskIds.identitySessionId());
        session.setUserId(user.getUserId());
        session.setTenantId(platformSession ? null : member.getTenantId());
        session.setMembershipId(member.getMemberId());
        session.setWorkspaceId(platformSession ? null : request.workspaceId());
        session.setAppId(platformSession ? null : request.appId());
        session.setEnvironmentId(platformSession ? null : request.environment());
        session.setSessionTokenJti(accessToken.jti());
        session.setRefreshTokenHash(refreshToken.hash());
        session.setRefreshExpiresAt(now.plusSeconds(REFRESH_TTL_SECONDS));
        session.setSessionPurpose(purpose);
        session.setDeviceIdHash(metadata.deviceIdHash());
        session.setDeviceName(metadata.deviceName());
        session.setLoginIpHash(metadata.loginIpHash());
        session.setUaHash(metadata.userAgentHash());
        session.setIssuedAt(toLocalDateTime(accessToken.issuedAt()));
        session.setExpiresAt(toLocalDateTime(accessToken.expiresAt()));
        session.setLastSeenAt(now);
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

        user.setLastLoginAt(now);
        user.setUpdatedAt(now);
        platformUserMapper.updateById(user);
        return toView(
                accessToken,
                refreshToken.value(),
                accessTtl,
                user,
                member,
                request.workspaceId(),
                request.appId(),
                request.environment(),
                purpose);
    }

    @Transactional
    public SessionView refresh(RefreshSessionRequest request, String requestId, String traceId) {
        if (request == null || request.refreshToken() == null || request.refreshToken().isBlank()) {
            throw new IllegalArgumentException("refreshToken must not be blank");
        }
        String currentHash = refreshTokenService.hash(request.refreshToken());
        IdentitySessionEntity session =
                identitySessionMapper.selectOne(
                        new LambdaQueryWrapper<IdentitySessionEntity>()
                                .eq(IdentitySessionEntity::getRefreshTokenHash, currentHash)
                                .eq(IdentitySessionEntity::getActive, true)
                                .eq(IdentitySessionEntity::getRowStatus, "ACTIVE")
                                .last("LIMIT 1"));
        LocalDateTime now = LocalDateTime.now();
        if (session == null
                || session.getRefreshExpiresAt() == null
                || !session.getRefreshExpiresAt().isAfter(now)) {
            throw new IllegalStateException(
                    "refresh token is invalid, expired, or already rotated");
        }

        String purpose = defaultValue(session.getSessionPurpose(), "WEB").toUpperCase();
        boolean platformSession = "PLATFORM_ADMIN".equals(purpose);
        TenantMemberEntity member = activeMember(session.getMembershipId());
        if (!platformSession && !Objects.equals(member.getTenantId(), session.getTenantId())) {
            throw new IllegalArgumentException("refresh token scope does not match membership");
        }
        PlatformUserEntity user = activeUser(session.getUserId());
        assertPlatformRoleIfRequired(user.getUserId(), purpose);
        if (!platformSession) {
            validateScope(
                    session.getTenantId(),
                    session.getWorkspaceId(),
                    session.getAppId(),
                    session.getEnvironmentId());
        }

        JwtTokenService.IssuedToken accessToken =
                issueAccessToken(
                        user,
                        member,
                        session.getWorkspaceId(),
                        session.getAppId(),
                        session.getEnvironmentId(),
                        purpose,
                        DEFAULT_ACCESS_TTL_SECONDS);
        RefreshTokenService.IssuedRefreshToken nextRefreshToken = refreshTokenService.issue();
        String effectiveRequestId = defaultValue(requestId, RiskIds.requestId());
        int updated =
                identitySessionMapper.rotateRefreshToken(
                        session.getIdentitySessionId(),
                        currentHash,
                        accessToken.jti(),
                        nextRefreshToken.hash(),
                        toLocalDateTime(accessToken.issuedAt()),
                        toLocalDateTime(accessToken.expiresAt()),
                        now,
                        user.getUserId(),
                        effectiveRequestId,
                        defaultValue(traceId, effectiveRequestId));
        if (updated != 1) {
            throw new IllegalStateException("refresh token has already been rotated");
        }
        return toView(
                accessToken,
                nextRefreshToken.value(),
                DEFAULT_ACCESS_TTL_SECONDS,
                user,
                member,
                session.getWorkspaceId(),
                session.getAppId(),
                session.getEnvironmentId(),
                purpose);
    }

    @Transactional
    public void revokeBearer(String authorization, String requestId, String traceId) {
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            throw new IllegalArgumentException("Authorization must use Bearer scheme");
        }
        JwtTokenService.VerifiedToken token =
                jwtTokenService.verify(authorization.substring(7).trim());
        revoke(token.jti(), token.userId(), requestId, traceId);
    }

    @Transactional
    public void revoke(String jti, String operatorId, String requestId, String traceId) {
        require(jti, "jti");
        IdentitySessionEntity session =
                identitySessionMapper.selectOne(
                        new LambdaQueryWrapper<IdentitySessionEntity>()
                                .eq(IdentitySessionEntity::getSessionTokenJti, jti)
                                .eq(IdentitySessionEntity::getActive, true)
                                .eq(IdentitySessionEntity::getRowStatus, "ACTIVE")
                                .last("LIMIT 1"));
        if (session == null) return;
        LocalDateTime now = LocalDateTime.now();
        session.setActive(false);
        session.setRefreshTokenHash(null);
        session.setRevokedAt(now);
        session.setUpdatedAt(now);
        session.setUpdatedBy(defaultValue(operatorId, session.getUserId()));
        session.setRequestId(defaultValue(requestId, session.getRequestId()));
        session.setTraceId(defaultValue(traceId, session.getTraceId()));
        identitySessionMapper.updateById(session);
    }

    private TenantMemberEntity activeMember(String memberId) {
        TenantMemberEntity member =
                tenantMemberMapper.selectOne(
                        new LambdaQueryWrapper<TenantMemberEntity>()
                                .eq(TenantMemberEntity::getMemberId, memberId)
                                .eq(TenantMemberEntity::getRowStatus, "ACTIVE")
                                .last("LIMIT 1"));
        if (member == null) throw new IllegalArgumentException("member not found");
        if (!"ACTIVE".equals(member.getStatus())) {
            throw new IllegalStateException("member must be ACTIVE before a session can be issued");
        }
        return member;
    }

    private PlatformUserEntity activeUser(String userId) {
        PlatformUserEntity user =
                platformUserMapper.selectOne(
                        new LambdaQueryWrapper<PlatformUserEntity>()
                                .eq(PlatformUserEntity::getUserId, userId)
                                .eq(PlatformUserEntity::getRowStatus, "ACTIVE")
                                .last("LIMIT 1"));
        if (user == null || !"ACTIVE".equals(user.getStatus())) {
            throw new IllegalStateException("platform user is not active");
        }
        return user;
    }

    private void validateScope(
            String tenantId, String workspaceId, String appId, String environmentId) {
        workspaceApplicationService.get(tenantId, workspaceId);
        applicationApplicationService.get(tenantId, workspaceId, appId);
        environmentApplicationService.get(tenantId, workspaceId, appId, environmentId);
    }

    private JwtTokenService.IssuedToken issueAccessToken(
            PlatformUserEntity user,
            TenantMemberEntity member,
            String workspaceId,
            String appId,
            String environmentId,
            String purpose,
            long accessTtl) {
        if ("PLATFORM_ADMIN".equals(purpose)) {
            return jwtTokenService.issuePlatform(user.getUserId(), member.getMemberId(), accessTtl);
        }
        return jwtTokenService.issue(
                user.getUserId(),
                member.getMemberId(),
                member.getTenantId(),
                workspaceId,
                appId,
                environmentId,
                accessTtl);
    }

    private static SessionView toView(
            JwtTokenService.IssuedToken accessToken,
            String refreshToken,
            long accessTtl,
            PlatformUserEntity user,
            TenantMemberEntity member,
            String workspaceId,
            String appId,
            String environmentId,
            String purpose) {
        boolean platform = "PLATFORM_ADMIN".equals(purpose);
        return new SessionView(
                accessToken.value(),
                refreshToken,
                "Bearer",
                accessToken.jti(),
                accessTtl,
                REFRESH_TTL_SECONDS,
                platform ? JwtTokenService.PLATFORM_ACTOR : JwtTokenService.TENANT_ACTOR,
                user.getUserId(),
                member.getMemberId(),
                platform ? null : member.getTenantId(),
                platform ? null : workspaceId,
                platform ? null : appId,
                platform ? null : environmentId);
    }

    private void assertPlatformRoleIfRequired(String userId, String purpose) {
        if ("PLATFORM_ADMIN".equals(purpose)
                && platformUserMapper.countActivePlatformRoles(userId) <= 0) {
            throw new IllegalStateException("active platform role is required");
        }
    }

    private static void validate(CreateSessionRequest request) {
        if (request == null) throw new IllegalArgumentException("request must not be null");
        require(request.memberId(), "memberId");
        require(request.identityProvider(), "identityProvider");
        require(request.providerSubject(), "providerSubject");
        if (request.sessionPurpose() != null
                && !request.sessionPurpose().isBlank()
                && !request.sessionPurpose()
                        .trim()
                        .toUpperCase()
                        .matches("WEB|ADMIN_API|PLATFORM_ADMIN|SUPPORT_TOOL|EMERGENCY_TOOL")) {
            throw new IllegalArgumentException("sessionPurpose is invalid");
        }
        if (request.expiresInSeconds() != null
                && (request.expiresInSeconds() < 60
                        || request.expiresInSeconds() > MAX_ACCESS_TTL_SECONDS)) {
            throw new IllegalArgumentException("expiresInSeconds must be between 60 and 86400");
        }
    }

    private static String normalizePurpose(String purpose) {
        return purpose == null || purpose.isBlank() ? "WEB" : purpose.trim().toUpperCase();
    }

    private static void requireTenantScope(String workspaceId, String appId, String environmentId) {
        require(workspaceId, "workspaceId");
        require(appId, "appId");
        require(environmentId, "environment");
    }

    private static void require(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
    }

    private static LocalDateTime toLocalDateTime(Instant value) {
        return LocalDateTime.ofInstant(value, ZoneId.systemDefault());
    }

    private static String defaultValue(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }
}
