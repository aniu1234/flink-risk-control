package com.qinyadan.risk.control.identity.api;

import com.qinyadan.risk.control.identity.application.IdentitySessionApplicationService;
import com.qinyadan.risk.control.identity.application.SessionClientMetadata;
import com.qinyadan.risk.control.identity.infrastructure.IdentitySecurityEventRecorder;
import com.qinyadan.risk.control.identity.infrastructure.SessionClientMetadataFactory;
import com.qinyadan.risk.control.identity.infrastructure.TrustedIdentityExchangeVerifier;
import com.qinyadan.risk.platform.context.TenantContextHolder;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth/sessions")
@RequiredArgsConstructor
public class IdentitySessionController {
    private final IdentitySessionApplicationService identitySessionApplicationService;
    private final TrustedIdentityExchangeVerifier trustedIdentityExchangeVerifier;
    private final IdentitySecurityEventRecorder securityEventRecorder;

    /** Exchanges an already authenticated external identity for a RiskFlow session. */
    @PostMapping
    public ResponseEntity<SessionView> create(
            @RequestBody CreateSessionRequest request,
            @RequestHeader(value = "X-RiskFlow-Identity-Assertion", required = false)
                    String identityAssertion,
            @RequestHeader(value = "X-Request-Id", required = false) String requestId,
            @RequestHeader(value = "X-Trace-Id", required = false) String traceId,
            HttpServletRequest servletRequest) {
        SessionClientMetadata metadata = SessionClientMetadataFactory.from(servletRequest);
        if (!trustedIdentityExchangeVerifier.isTrusted(identityAssertion)) {
            securityEventRecorder.loginFailure(
                    request, metadata, "identity assertion is not trusted", requestId, traceId);
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        try {
            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(
                            identitySessionApplicationService.create(
                                    request, requestId, traceId, metadata));
        } catch (IllegalArgumentException | IllegalStateException failure) {
            securityEventRecorder.loginFailure(
                    request, metadata, failure.getMessage(), requestId, traceId);
            throw failure;
        }
    }

    @PostMapping("/refresh")
    public ResponseEntity<SessionView> refresh(
            @RequestBody RefreshSessionRequest request,
            @RequestHeader(value = "X-Request-Id", required = false) String requestId,
            @RequestHeader(value = "X-Trace-Id", required = false) String traceId) {
        return ResponseEntity.ok(
                identitySessionApplicationService.refresh(request, requestId, traceId));
    }

    @DeleteMapping("/current")
    public ResponseEntity<Void> logout(
            @RequestHeader("Authorization") String authorization,
            @RequestHeader(value = "X-Request-Id", required = false) String requestId,
            @RequestHeader(value = "X-Trace-Id", required = false) String traceId) {
        identitySessionApplicationService.revokeBearer(authorization, requestId, traceId);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{jti}")
    @RequirePermission("identity.session.revoke")
    public ResponseEntity<Void> revoke(
            @PathVariable String jti,
            @RequestHeader(value = "X-Request-Id", required = false) String requestId,
            @RequestHeader(value = "X-Trace-Id", required = false) String traceId) {
        identitySessionApplicationService.revoke(
                jti, TenantContextHolder.require().getSubjectId(), requestId, traceId);
        return ResponseEntity.noContent().build();
    }
}
