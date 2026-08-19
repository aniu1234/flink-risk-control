package com.qinyadan.risk.control.credential.api;

import com.qinyadan.risk.contracts.credential.CredentialResolveRequest;
import com.qinyadan.risk.contracts.credential.CredentialScope;
import com.qinyadan.risk.control.credential.application.CredentialResolutionApplicationService;
import com.qinyadan.risk.control.credential.infrastructure.InternalServiceAssertionVerifier;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/internal/v1/credentials")
public class CredentialResolutionController {
    private final CredentialResolutionApplicationService resolutionService;
    private final InternalServiceAssertionVerifier serviceAssertionVerifier;

    @PostMapping("/resolve")
    public ResponseEntity<CredentialScope> resolve(
            @RequestHeader(value = "X-RiskFlow-Service-Assertion", required = false)
                    String serviceAssertion,
            @RequestBody CredentialResolveRequest request) {
        if (!serviceAssertionVerifier.isTrusted(serviceAssertion)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return resolutionService
                .resolve(request)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.status(HttpStatus.UNAUTHORIZED).build());
    }
}
