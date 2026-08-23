package com.qinyadan.risk.analytics.infrastructure;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class InternalAnalyticsAuthFilter extends OncePerRequestFilter {
    static final String AUTHENTICATED_ATTRIBUTE =
            InternalAnalyticsAuthFilter.class.getName() + ".authenticated";

    private final byte[] expectedToken;

    public InternalAnalyticsAuthFilter(
            @Value("${riskflow.analytics.internal-api-token:}") String internalApiToken) {
        expectedToken =
                internalApiToken == null
                        ? new byte[0]
                        : internalApiToken.trim().getBytes(StandardCharsets.UTF_8);
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String uri = request.getRequestURI();
        return uri == null || !uri.startsWith("/internal/v1/analytics/");
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        if (expectedToken.length == 0) {
            response.sendError(
                    HttpServletResponse.SC_SERVICE_UNAVAILABLE,
                    "analytics internal authentication is not configured");
            return;
        }
        String authorization = request.getHeader("Authorization");
        byte[] supplied = bearerToken(authorization).getBytes(StandardCharsets.UTF_8);
        if (!MessageDigest.isEqual(expectedToken, supplied)) {
            response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "invalid internal identity");
            return;
        }
        request.setAttribute(AUTHENTICATED_ATTRIBUTE, Boolean.TRUE);
        filterChain.doFilter(request, response);
    }

    private static String bearerToken(String authorization) {
        if (authorization == null || !authorization.startsWith("Bearer ")) return "";
        return authorization.substring(7).trim();
    }
}
