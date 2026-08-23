package com.qinyadan.risk.control.release.api;

import com.qinyadan.risk.contracts.release.RuntimeAck;
import com.qinyadan.risk.control.credential.infrastructure.InternalServiceAssertionVerifier;
import com.qinyadan.risk.control.release.api.ReleaseViews.ReleaseView;
import com.qinyadan.risk.control.release.application.ReleaseApplicationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/internal/v1/releases/acks")
@RequiredArgsConstructor
public class InternalReleaseAckController {
    private final ReleaseApplicationService releaseService;
    private final InternalServiceAssertionVerifier assertionVerifier;

    @PostMapping
    public ResponseEntity<ReleaseView> acknowledge(
            @RequestHeader(value = "X-RiskFlow-Service-Assertion", required = false)
                    String serviceAssertion,
            @RequestHeader("X-Request-Id") String requestId,
            @RequestHeader(value = "X-Trace-Id", required = false) String traceId,
            @RequestBody RuntimeAck request) {
        if (!assertionVerifier.isTrusted(serviceAssertion)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        ReleaseAckRequest ack =
                new ReleaseAckRequest(
                        request.workspaceId(),
                        request.runtimeType(),
                        request.instanceId(),
                        request.stage(),
                        request.status(),
                        request.runtimeVersion(),
                        request.message());
        return ResponseEntity.ok(
                releaseService.acknowledge(
                        request.tenantId(),
                        request.workspaceId(),
                        request.appId(),
                        request.environmentId(),
                        request.releaseId(),
                        ack,
                        requestId,
                        traceId));
    }
}
