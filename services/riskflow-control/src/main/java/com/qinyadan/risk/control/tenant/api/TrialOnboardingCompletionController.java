package com.qinyadan.risk.control.tenant.api;

import com.qinyadan.risk.control.tenant.application.TrialOnboardingCompletionApplicationService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/tenant-onboardings")
public class TrialOnboardingCompletionController {
    private final TrialOnboardingCompletionApplicationService applicationService;

    public TrialOnboardingCompletionController(
            TrialOnboardingCompletionApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @PostMapping("/{taskId}/complete")
    public ResponseEntity<CompleteTrialOnboardingView> complete(
            @PathVariable String taskId,
            @RequestBody CompleteTrialOnboardingRequest request,
            @RequestHeader("X-Request-Id") String requestId,
            @RequestHeader(value = "X-Operator-Id", required = false) String operatorId,
            @RequestHeader(value = "X-Trace-Id", required = false) String traceId) {
        return ResponseEntity.ok(
                applicationService.complete(taskId, request, operatorId, requestId, traceId));
    }
}
