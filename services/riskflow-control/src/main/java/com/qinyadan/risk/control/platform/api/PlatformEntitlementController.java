package com.qinyadan.risk.control.platform.api;

import com.qinyadan.risk.control.entitlement.api.QuotaRequests.CreatePlanVersion;
import com.qinyadan.risk.control.entitlement.api.QuotaRequests.UpsertOverride;
import com.qinyadan.risk.control.entitlement.api.QuotaViews.PlanVersionView;
import com.qinyadan.risk.control.entitlement.api.QuotaViews.TenantEntitlementOverrideView;
import com.qinyadan.risk.control.entitlement.application.QuotaEntitlementApplicationService;
import com.qinyadan.risk.platform.context.PlatformContextHolder;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/platform")
@RequiredArgsConstructor
public class PlatformEntitlementController {
    private final QuotaEntitlementApplicationService applicationService;

    @GetMapping("/plans")
    @RequirePlatformPermission("platform.entitlement.read")
    public List<PlanVersionView> listPlans() {
        return applicationService.listPlans();
    }

    @PostMapping("/plans/versions")
    @ResponseStatus(HttpStatus.CREATED)
    @RequirePlatformPermission("platform.entitlement.write")
    public PlanVersionView createPlanVersion(@RequestBody CreatePlanVersion request) {
        return applicationService.createPlanVersion(
                request, PlatformContextHolder.require().subjectId());
    }

    @GetMapping("/tenants/{tenantId}/entitlement-overrides")
    @RequirePlatformPermission("platform.entitlement.read")
    public List<TenantEntitlementOverrideView> overrides(@PathVariable String tenantId) {
        return applicationService.listOverrides(tenantId);
    }

    @PostMapping("/tenants/{tenantId}/entitlement-overrides")
    @ResponseStatus(HttpStatus.CREATED)
    @RequirePlatformPermission("platform.entitlement.write")
    public TenantEntitlementOverrideView upsertOverride(
            @PathVariable String tenantId,
            @RequestBody UpsertOverride request,
            @RequestHeader("X-Request-Id") String requestId,
            @RequestHeader(value = "X-Trace-Id", required = false) String traceId) {
        return applicationService.upsertOverride(
                tenantId, request, PlatformContextHolder.require().subjectId(), requestId, traceId);
    }
}
