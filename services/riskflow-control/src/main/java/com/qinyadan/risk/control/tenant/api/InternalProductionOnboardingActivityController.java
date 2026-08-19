package com.qinyadan.risk.control.tenant.api;

import com.qinyadan.risk.contracts.onboarding.ProductionOnboardingActivityResult;
import com.qinyadan.risk.contracts.onboarding.ProductionOnboardingCommand;
import com.qinyadan.risk.control.credential.infrastructure.InternalServiceAssertionVerifier;
import com.qinyadan.risk.control.tenant.application.ProductionOnboardingActivityApplicationService;
import com.qinyadan.risk.control.tenant.application.ProductionOnboardingPendingException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/internal/v1/production-onboardings/{taskId}")
public class InternalProductionOnboardingActivityController {
    private final ProductionOnboardingActivityApplicationService service;
    private final InternalServiceAssertionVerifier assertionVerifier;

    @PostMapping("/steps/{stepCode}/execute")
    public ResponseEntity<ProductionOnboardingActivityResult> execute(
            @RequestHeader(value = "X-RiskFlow-Service-Assertion", required = false)
                    String assertion,
            @PathVariable String taskId,
            @PathVariable String stepCode,
            @RequestBody ProductionOnboardingCommand command) {
        if (!assertionVerifier.isTrusted(assertion))
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        requireTask(taskId, command);
        return ResponseEntity.ok(service.execute(command, stepCode));
    }

    @PostMapping("/steps/{stepCode}/compensate")
    public ResponseEntity<Void> compensate(
            @RequestHeader(value = "X-RiskFlow-Service-Assertion", required = false)
                    String assertion,
            @PathVariable String taskId,
            @PathVariable String stepCode,
            @RequestBody ProductionOnboardingCompensationRequest request) {
        if (!assertionVerifier.isTrusted(assertion))
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        requireTask(taskId, request == null ? null : request.command());
        service.compensate(request.command(), stepCode, request.reason());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/fail")
    public ResponseEntity<Void> fail(
            @RequestHeader(value = "X-RiskFlow-Service-Assertion", required = false)
                    String assertion,
            @PathVariable String taskId,
            @RequestBody ProductionOnboardingCompensationRequest request) {
        if (!assertionVerifier.isTrusted(assertion))
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        requireTask(taskId, request == null ? null : request.command());
        service.fail(request.command(), request.reason());
        return ResponseEntity.noContent().build();
    }

    @ExceptionHandler(ProductionOnboardingPendingException.class)
    public ResponseEntity<Void> pending() {
        return ResponseEntity.status(HttpStatus.CONFLICT).build();
    }

    private static void requireTask(String taskId, ProductionOnboardingCommand command) {
        if (command == null || !taskId.equals(command.taskId())) {
            throw new IllegalArgumentException("taskId does not match workflow command");
        }
    }
}
