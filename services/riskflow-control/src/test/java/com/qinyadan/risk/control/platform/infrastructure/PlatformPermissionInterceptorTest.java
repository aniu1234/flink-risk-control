package com.qinyadan.risk.control.platform.infrastructure;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.qinyadan.risk.control.platform.api.RequirePlatformPermission;
import com.qinyadan.risk.control.platform.application.PlatformPermissionAuthorizer;
import com.qinyadan.risk.platform.context.PlatformContext;
import com.qinyadan.risk.platform.context.PlatformContextHolder;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.method.HandlerMethod;

class PlatformPermissionInterceptorTest {
    private final PlatformPermissionAuthorizer authorizer =
            mock(PlatformPermissionAuthorizer.class);
    private final PlatformPermissionInterceptor interceptor =
            new PlatformPermissionInterceptor(authorizer);

    @AfterEach
    void clearContext() {
        PlatformContextHolder.clear();
    }

    @Test
    void rejectsRequestWithoutPlatformIdentity() throws Exception {
        HttpServletResponse response = mock(HttpServletResponse.class);

        assertFalse(
                interceptor.preHandle(
                        mock(HttpServletRequest.class), response, protectedHandler()));
        verify(response)
                .sendError(
                        HttpServletResponse.SC_UNAUTHORIZED,
                        "trusted platform identity is required");
    }

    @Test
    void allowsPlatformIdentityWithRequiredPermission() throws Exception {
        PlatformContext context = PlatformContext.fromTrustedClaims("platform-user-1");
        PlatformContextHolder.set(context);
        when(authorizer.isAllowed(context, "platform.tenant.read")).thenReturn(true);

        assertTrue(
                interceptor.preHandle(
                        mock(HttpServletRequest.class),
                        mock(HttpServletResponse.class),
                        protectedHandler()));
    }

    private static HandlerMethod protectedHandler() throws NoSuchMethodException {
        return new HandlerMethod(
                new ProtectedHandler(), ProtectedHandler.class.getMethod("handle"));
    }

    private static final class ProtectedHandler {
        @RequirePlatformPermission("platform.tenant.read")
        public void handle() {}
    }
}
