package com.qinyadan.risk.control.identity.api;

import com.qinyadan.risk.control.identity.application.IdentitySessionApplicationService;
import com.qinyadan.risk.control.identity.infrastructure.TrustedIdentityExchangeVerifier;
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

    /** Exchanges an already authenticated external identity for a RiskFlow session. */
    @PostMapping
    public ResponseEntity<SessionView> create(
            @RequestBody CreateSessionRequest request,
            @RequestHeader(value = "X-RiskFlow-Identity-Assertion", required = false) String identityAssertion,
            @RequestHeader(value = "X-Request-Id", required = false) String requestId,
            @RequestHeader(value = "X-Trace-Id", required = false) String traceId) {
        if (!trustedIdentityExchangeVerifier.isTrusted(identityAssertion)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(
                identitySessionApplicationService.create(request, requestId, traceId)
        );
    }

    @PostMapping("/refresh")
    public ResponseEntity<SessionView> refresh(
            @RequestBody RefreshSessionRequest request,
            @RequestHeader(value = "X-Request-Id", required = false) String requestId,
            @RequestHeader(value = "X-Trace-Id", required = false) String traceId) {
        return ResponseEntity.ok(identitySessionApplicationService.refresh(request, requestId, traceId));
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
            @RequestHeader(value = "X-Operator-Id", required = false) String operatorId,
            @RequestHeader(value = "X-Request-Id", required = false) String requestId,
            @RequestHeader(value = "X-Trace-Id", required = false) String traceId) {
        identitySessionApplicationService.revoke(jti, operatorId, requestId, traceId);
        return ResponseEntity.noContent().build();
    }
}
