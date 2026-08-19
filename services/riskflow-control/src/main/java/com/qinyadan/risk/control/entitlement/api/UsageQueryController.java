package com.qinyadan.risk.control.entitlement.api;

import com.qinyadan.risk.control.entitlement.api.UsageViews.UsageSummaryView;
import com.qinyadan.risk.control.entitlement.application.UsageQueryApplicationService;
import com.qinyadan.risk.control.identity.api.RequirePermission;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/tenants/{tenantId}/usage-summary")
public class UsageQueryController {
    private final UsageQueryApplicationService applicationService;

    @GetMapping
    @RequirePermission("billing.subscription.read")
    public UsageSummaryView summary(
            @PathVariable String tenantId,
            @RequestParam String workspaceId,
            @RequestParam String appId,
            @RequestParam String environmentId,
            @RequestParam(required = false) String period) {
        return applicationService.summary(tenantId, workspaceId, appId, environmentId, period);
    }
}
