package com.qinyadan.risk.control.tenant.api;

import com.qinyadan.risk.control.platform.api.RequirePlatformPermission;
import com.qinyadan.risk.control.tenant.application.TrialOnboardingCompletionApplicationService;
import com.qinyadan.risk.platform.context.PlatformContextHolder;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/platform/tenant-onboardings")
public class TrialOnboardingCompletionController {
    private final TrialOnboardingCompletionApplicationService applicationService;

    public TrialOnboardingCompletionController(
            TrialOnboardingCompletionApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @PostMapping("/{taskId}/complete")
    @RequirePlatformPermission("platform.tenant.write")
    public ResponseEntity<CompleteTrialOnboardingView> complete(
            @PathVariable String taskId,
            @RequestBody CompleteTrialOnboardingRequest request,
            @RequestHeader("X-Request-Id") String requestId,
            @RequestHeader(value = "X-Trace-Id", required = false) String traceId) {
        return ResponseEntity.ok(
                applicationService.complete(
                        taskId,
                        request,
                        PlatformContextHolder.require().subjectId(),
                        requestId,
                        traceId));
    }
}
