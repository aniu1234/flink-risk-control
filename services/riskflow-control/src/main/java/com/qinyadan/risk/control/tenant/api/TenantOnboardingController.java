package com.qinyadan.risk.control.tenant.api;

import com.qinyadan.risk.control.platform.api.RequirePlatformPermission;
import com.qinyadan.risk.control.tenant.application.TenantOnboardingApplicationService;
import com.qinyadan.risk.platform.context.PlatformContextHolder;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/platform/tenant-onboardings")
public class TenantOnboardingController {
    private final TenantOnboardingApplicationService onboardingService;

    public TenantOnboardingController(TenantOnboardingApplicationService onboardingService) {
        this.onboardingService = onboardingService;
    }

    @PostMapping
    @RequirePlatformPermission("platform.tenant.write")
    public ResponseEntity<TenantOnboardingView> onboard(
            @RequestBody TenantOnboardingRequest request,
            @RequestHeader(value = "X-Request-Id", required = false) String requestId,
            @RequestHeader(value = "X-Trace-Id", required = false) String traceId) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(
                        onboardingService.onboard(
                                request,
                                PlatformContextHolder.require().subjectId(),
                                requestId,
                                traceId));
    }
}
