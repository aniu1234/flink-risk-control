package com.qinyadan.risk.control.entitlement.api;

import com.qinyadan.risk.control.entitlement.api.QuotaRequests.CreatePlanVersion;
import com.qinyadan.risk.control.entitlement.api.QuotaRequests.UpsertOverride;
import com.qinyadan.risk.control.entitlement.api.QuotaViews.PlanVersionView;
import com.qinyadan.risk.control.entitlement.api.QuotaViews.TenantEntitlementOverrideView;
import com.qinyadan.risk.control.entitlement.api.QuotaViews.TenantQuotaView;
import com.qinyadan.risk.control.entitlement.application.QuotaEntitlementApplicationService;
import com.qinyadan.risk.control.identity.api.RequirePermission;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
public class QuotaEntitlementController {
    private final QuotaEntitlementApplicationService applicationService;

    @GetMapping("/api/v1/plans")
    @RequirePermission("billing.subscription.read")
    public List<PlanVersionView> listPlans() {
        return applicationService.listPlans();
    }

    @PostMapping("/api/v1/plans/versions")
    @RequirePermission("billing.subscription.write")
    public ResponseEntity<PlanVersionView> createPlanVersion(
            @RequestBody CreatePlanVersion request,
            @RequestHeader(value = "X-Operator-Id", required = false) String operatorId) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(applicationService.createPlanVersion(request, operatorId));
    }

    @GetMapping("/api/v1/tenants/{tenantId}/quota")
    @RequirePermission("billing.subscription.read")
    public TenantQuotaView quota(
            @PathVariable String tenantId,
            @RequestParam String workspaceId,
            @RequestParam String appId,
            @RequestParam String environmentId) {
        return applicationService.resolve(tenantId, workspaceId, appId, environmentId);
    }

    @GetMapping("/api/v1/tenants/{tenantId}/entitlement-overrides")
    @RequirePermission("billing.subscription.read")
    public List<TenantEntitlementOverrideView> overrides(@PathVariable String tenantId) {
        return applicationService.listOverrides(tenantId);
    }

    @PostMapping("/api/v1/tenants/{tenantId}/entitlement-overrides")
    @RequirePermission("billing.subscription.write")
    public ResponseEntity<TenantEntitlementOverrideView> upsertOverride(
            @PathVariable String tenantId,
            @RequestBody UpsertOverride request,
            @RequestHeader(value = "X-Operator-Id", required = false) String operatorId,
            @RequestHeader("X-Request-Id") String requestId,
            @RequestHeader(value = "X-Trace-Id", required = false) String traceId) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(
                        applicationService.upsertOverride(
                                tenantId, request, operatorId, requestId, traceId));
    }
}
