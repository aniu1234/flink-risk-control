package com.qinyadan.risk.control.eventing.api;

import com.qinyadan.risk.contracts.event.EventIngestCommand;
import com.qinyadan.risk.contracts.event.EventIngestReceipt;
import com.qinyadan.risk.control.credential.infrastructure.InternalServiceAssertionVerifier;
import com.qinyadan.risk.control.eventing.application.EventIngestApplicationService;
import com.qinyadan.risk.control.eventing.application.EventIngestConflictException;
import com.qinyadan.risk.control.eventing.application.EventQuotaExceededException;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/internal/v1/event-ingest")
public class InternalEventIngestController {
    private final EventIngestApplicationService applicationService;
    private final InternalServiceAssertionVerifier serviceAssertionVerifier;

    @PostMapping
    public ResponseEntity<EventIngestReceipt> record(
            @RequestHeader(value = "X-RiskFlow-Service-Assertion", required = false)
                    String assertion,
            @RequestBody EventIngestCommand command) {
        if (!serviceAssertionVerifier.isTrusted(assertion))
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        return ResponseEntity.ok(applicationService.record(command));
    }

    @GetMapping("/{eventId}")
    public ResponseEntity<EventIngestReceipt> find(
            @RequestHeader(value = "X-RiskFlow-Service-Assertion", required = false)
                    String assertion,
            @PathVariable("eventId") String eventId,
            @RequestParam("tenantId") String tenantId,
            @RequestParam("workspaceId") String workspaceId,
            @RequestParam("appId") String appId,
            @RequestParam("environmentId") String environmentId) {
        if (!serviceAssertionVerifier.isTrusted(assertion))
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        return applicationService
                .find(tenantId, workspaceId, appId, environmentId, eventId)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PostMapping("/replay")
    public ResponseEntity<EventIngestReceipt> replay(
            @RequestHeader(value = "X-RiskFlow-Service-Assertion", required = false)
                    String assertion,
            @RequestBody EventIngestCommand command) {
        if (!serviceAssertionVerifier.isTrusted(assertion))
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        return applicationService
                .replay(command)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @ExceptionHandler(EventIngestConflictException.class)
    public ResponseEntity<Void> conflict() {
        return ResponseEntity.status(HttpStatus.CONFLICT).build();
    }

    @ExceptionHandler(EventQuotaExceededException.class)
    public ResponseEntity<Map<String, Object>> quotaExceeded(EventQuotaExceededException failure) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("code", "QUOTA_EXCEEDED");
        body.put("message", failure.getMessage());
        body.put("metricCode", failure.getMetricCode());
        body.put("policy", failure.getPolicy());
        body.put("used", failure.getUsed());
        body.put("limit", failure.getLimit());
        body.put("retryAfterSeconds", failure.getRetryAfterSeconds());
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header("Retry-After", String.valueOf(failure.getRetryAfterSeconds()))
                .body(body);
    }
}
