package com.qinyadan.risk.control.identity.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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
import java.time.LocalDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class IdentitySessionApplicationServiceTest {
    private final TenantMemberMapper memberMapper = mock(TenantMemberMapper.class);
    private final PlatformUserMapper userMapper = mock(PlatformUserMapper.class);
    private final IdentitySessionMapper sessionMapper = mock(IdentitySessionMapper.class);
    private final WorkspaceApplicationService workspaceService =
            mock(WorkspaceApplicationService.class);
    private final ApplicationApplicationService applicationService =
            mock(ApplicationApplicationService.class);
    private final EnvironmentApplicationService environmentService =
            mock(EnvironmentApplicationService.class);
    private final JwtTokenService jwtTokenService =
            new JwtTokenService("riskflow-test-secret-at-least-32-bytes");
    private final RefreshTokenService refreshTokenService = new RefreshTokenService();
    private IdentitySessionApplicationService service;

    @BeforeEach
    void setUp() {
        service =
                new IdentitySessionApplicationService(
                        memberMapper,
                        userMapper,
                        sessionMapper,
                        workspaceService,
                        applicationService,
                        environmentService,
                        jwtTokenService,
                        refreshTokenService);
    }

    @Test
    @SuppressWarnings("unchecked")
    void rotatesRefreshTokenAndIssuesScopedAccessToken() {
        String currentRefreshToken = refreshTokenService.issue().value();
        when(sessionMapper.selectOne(any(LambdaQueryWrapper.class)))
                .thenReturn(session(currentRefreshToken));
        when(memberMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(member());
        when(userMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(user());
        when(sessionMapper.rotateRefreshToken(
                        any(), any(), any(), any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(1);

        SessionView view =
                service.refresh(new RefreshSessionRequest(currentRefreshToken), "req-1", "trace-1");

        assertNotEquals(currentRefreshToken, view.refreshToken());
        JwtTokenService.VerifiedToken verified = jwtTokenService.verify(view.accessToken());
        assertEquals(JwtTokenService.TENANT_ACTOR, verified.actorType());
        assertEquals("tenant-1", verified.tenantId());
        assertEquals("workspace-1", verified.workspaceId());
        assertEquals("app-1", verified.appId());
        assertEquals("PROD", verified.environment());
    }

    @Test
    @SuppressWarnings("unchecked")
    void createsPlatformSessionWithoutTenantScope() {
        when(memberMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(member());
        when(userMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(user());
        when(userMapper.countActivePlatformRoles("user-1")).thenReturn(1L);

        SessionView view =
                service.create(
                        new CreateSessionRequest(
                                "member-1",
                                null,
                                null,
                                null,
                                "PLATFORM_ADMIN",
                                900L,
                                "oidc",
                                "subject-1"),
                        "req-platform",
                        "trace-platform");

        assertEquals(JwtTokenService.PLATFORM_ACTOR, view.actorType());
        assertNull(view.tenantId());
        assertNull(view.workspaceId());
        assertNull(view.appId());
        assertNull(view.environment());
        JwtTokenService.VerifiedToken verified = jwtTokenService.verify(view.accessToken());
        assertEquals(JwtTokenService.PLATFORM_ACTOR, verified.actorType());
        assertNull(verified.tenantId());
        assertNull(verified.workspaceId());
        assertNull(verified.appId());
        assertNull(verified.environment());

        ArgumentCaptor<IdentitySessionEntity> session =
                ArgumentCaptor.forClass(IdentitySessionEntity.class);
        verify(sessionMapper).insert(session.capture());
        assertEquals("PLATFORM_ADMIN", session.getValue().getSessionPurpose());
        assertNull(session.getValue().getTenantId());
        assertNull(session.getValue().getWorkspaceId());
    }

    @Test
    @SuppressWarnings("unchecked")
    void rejectsPlatformSessionWithoutActivePlatformRole() {
        when(memberMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(member());
        when(userMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(user());
        when(userMapper.countActivePlatformRoles("user-1")).thenReturn(0L);

        assertThrows(
                IllegalStateException.class,
                () ->
                        service.create(
                                new CreateSessionRequest(
                                        "member-1",
                                        null,
                                        null,
                                        null,
                                        "PLATFORM_ADMIN",
                                        900L,
                                        "oidc",
                                        "subject-1"),
                                "req-platform-denied",
                                "trace-platform-denied"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void rejectsRefreshTokenWhenAnotherRequestAlreadyRotatedIt() {
        String currentRefreshToken = refreshTokenService.issue().value();
        when(sessionMapper.selectOne(any(LambdaQueryWrapper.class)))
                .thenReturn(session(currentRefreshToken));
        when(memberMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(member());
        when(userMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(user());
        when(sessionMapper.rotateRefreshToken(
                        any(), any(), any(), any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(0);

        assertThrows(
                IllegalStateException.class,
                () ->
                        service.refresh(
                                new RefreshSessionRequest(currentRefreshToken),
                                "req-2",
                                "trace-2"));
    }

    private IdentitySessionEntity session(String refreshToken) {
        IdentitySessionEntity value = new IdentitySessionEntity();
        value.setIdentitySessionId("session-1");
        value.setUserId("user-1");
        value.setTenantId("tenant-1");
        value.setMembershipId("member-1");
        value.setWorkspaceId("workspace-1");
        value.setAppId("app-1");
        value.setEnvironmentId("PROD");
        value.setRefreshTokenHash(refreshTokenService.hash(refreshToken));
        value.setRefreshExpiresAt(LocalDateTime.now().plusDays(1));
        value.setActive(true);
        value.setRowStatus("ACTIVE");
        return value;
    }

    private static TenantMemberEntity member() {
        TenantMemberEntity value = new TenantMemberEntity();
        value.setMemberId("member-1");
        value.setUserId("user-1");
        value.setTenantId("tenant-1");
        value.setIdentityProvider("oidc");
        value.setProviderSubject("subject-1");
        value.setStatus("ACTIVE");
        value.setRowStatus("ACTIVE");
        return value;
    }

    private static PlatformUserEntity user() {
        PlatformUserEntity value = new PlatformUserEntity();
        value.setUserId("user-1");
        value.setStatus("ACTIVE");
        value.setRowStatus("ACTIVE");
        return value;
    }
}
