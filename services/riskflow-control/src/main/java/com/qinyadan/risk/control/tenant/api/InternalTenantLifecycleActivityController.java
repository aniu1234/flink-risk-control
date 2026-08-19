package com.qinyadan.risk.control.tenant.api;

import com.qinyadan.risk.contracts.lifecycle.TenantLifecycleActivityResult;
import com.qinyadan.risk.contracts.lifecycle.TenantLifecycleCommand;
import com.qinyadan.risk.control.credential.infrastructure.InternalServiceAssertionVerifier;
import com.qinyadan.risk.control.tenant.application.TenantLifecycleActivityApplicationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/internal/v1/tenant-lifecycle-tasks/{taskId}")
@RequiredArgsConstructor
public class InternalTenantLifecycleActivityController {
    private final TenantLifecycleActivityApplicationService service;
    private final InternalServiceAssertionVerifier assertionVerifier;

    @PostMapping("/steps/{stepCode}/execute")
    public ResponseEntity<TenantLifecycleActivityResult> execute(
            @RequestHeader(value = "X-RiskFlow-Service-Assertion", required = false)
                    String assertion,
            @PathVariable String taskId,
            @PathVariable String stepCode,
            @RequestBody TenantLifecycleCommand command) {
        if (!assertionVerifier.isTrusted(assertion))
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        return ResponseEntity.ok(service.execute(taskId, stepCode, command));
    }

    @PostMapping("/steps/{stepCode}/compensate")
    public ResponseEntity<Void> compensate(
            @RequestHeader(value = "X-RiskFlow-Service-Assertion", required = false)
                    String assertion,
            @PathVariable String taskId,
            @PathVariable String stepCode,
            @RequestBody TenantLifecycleCommand command) {
        if (!assertionVerifier.isTrusted(assertion))
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        service.compensate(taskId, stepCode, command);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/fail")
    public ResponseEntity<Void> fail(
            @RequestHeader(value = "X-RiskFlow-Service-Assertion", required = false)
                    String assertion,
            @PathVariable String taskId,
            @RequestParam String reason,
            @RequestBody TenantLifecycleCommand command) {
        if (!assertionVerifier.isTrusted(assertion))
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        service.fail(taskId, command, reason);
        return ResponseEntity.noContent().build();
    }
}
