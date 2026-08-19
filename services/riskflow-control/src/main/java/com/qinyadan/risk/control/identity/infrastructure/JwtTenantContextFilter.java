package com.qinyadan.risk.control.identity.infrastructure;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.qinyadan.risk.platform.context.TenantContext;
import com.qinyadan.risk.platform.context.TenantContextHolder;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.Objects;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class JwtTenantContextFilter extends OncePerRequestFilter {
    private final JwtTokenService jwtTokenService;
    private final IdentitySessionMapper identitySessionMapper;

    public JwtTenantContextFilter(
            JwtTokenService jwtTokenService, IdentitySessionMapper identitySessionMapper) {
        this.jwtTokenService = jwtTokenService;
        this.identitySessionMapper = identitySessionMapper;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String authorization = request.getHeader("Authorization");
        if (authorization == null || authorization.isBlank()) {
            filterChain.doFilter(request, response);
            return;
        }
        if (!authorization.startsWith("Bearer ")) {
            unauthorized(response, "Authorization must use Bearer scheme");
            return;
        }

        try {
            JwtTokenService.VerifiedToken token =
                    jwtTokenService.verify(authorization.substring(7).trim());
            IdentitySessionEntity session =
                    identitySessionMapper.selectOne(
                            new LambdaQueryWrapper<IdentitySessionEntity>()
                                    .eq(IdentitySessionEntity::getSessionTokenJti, token.jti())
                                    .eq(IdentitySessionEntity::getActive, true)
                                    .eq(IdentitySessionEntity::getRowStatus, "ACTIVE")
                                    .last("LIMIT 1"));
            if (session == null
                    || session.getExpiresAt() == null
                    || session.getExpiresAt().isBefore(LocalDateTime.now())
                    || !sameSession(token, session)) {
                unauthorized(response, "session is inactive or does not match token");
                return;
            }

            TenantContext context =
                    TenantContext.fromTrustedClaims(
                            token.tenantId(),
                            token.workspaceId(),
                            token.appId(),
                            token.environment(),
                            token.userId());
            TenantContextHolder.set(context);
            request.setAttribute(TenantContextHolder.REQUEST_ATTRIBUTE, context);
            request.setAttribute(
                    StepUpInterceptor.SESSION_ATTRIBUTE, session.getIdentitySessionId());
            LocalDateTime seenAt = LocalDateTime.now();
            identitySessionMapper.touchLastSeen(
                    session.getIdentitySessionId(), seenAt, seenAt.minusMinutes(5));
            filterChain.doFilter(request, response);
        } catch (IllegalArgumentException e) {
            unauthorized(response, "access token is invalid");
        } finally {
            TenantContextHolder.clear();
        }
    }

    private static boolean sameSession(
            JwtTokenService.VerifiedToken token, IdentitySessionEntity session) {
        return Objects.equals(token.userId(), session.getUserId())
                && Objects.equals(token.memberId(), session.getMembershipId())
                && Objects.equals(token.tenantId(), session.getTenantId());
    }

    private static void unauthorized(HttpServletResponse response, String message)
            throws IOException {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType("application/json");
        response.getWriter()
                .write(
                        "{\"status\":401,\"error\":\"Unauthorized\",\"message\":\""
                                + message
                                + "\"}");
    }
}
