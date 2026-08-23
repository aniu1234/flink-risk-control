package com.qinyadan.risk.control.entitlement.api;

import com.qinyadan.risk.control.entitlement.api.QuotaViews.TenantQuotaView;
import com.qinyadan.risk.control.entitlement.application.QuotaEntitlementApplicationService;
import com.qinyadan.risk.control.identity.api.RequirePermission;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
public class QuotaEntitlementController {
    private final QuotaEntitlementApplicationService applicationService;

    @GetMapping("/api/v1/tenants/{tenantId}/quota")
    @RequirePermission("billing.subscription.read")
    public TenantQuotaView quota(
            @PathVariable String tenantId,
            @RequestParam String workspaceId,
            @RequestParam String appId,
            @RequestParam String environmentId) {
        return applicationService.resolve(tenantId, workspaceId, appId, environmentId);
    }
}
