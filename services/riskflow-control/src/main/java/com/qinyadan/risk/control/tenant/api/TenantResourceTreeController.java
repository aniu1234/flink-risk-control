package com.qinyadan.risk.control.tenant.api;

import com.qinyadan.risk.control.identity.api.RequirePermission;
import com.qinyadan.risk.control.tenant.application.TenantResourceTreeApplicationService;
import com.qinyadan.risk.platform.context.TenantContext;
import com.qinyadan.risk.platform.context.TenantContextHolder;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/tenants/{tenantId}/resource-tree")
public class TenantResourceTreeController {
    private final TenantResourceTreeApplicationService tenantResourceTreeApplicationService;

    @GetMapping
    @RequirePermission("tenant.read")
    public TenantResourceTreeView get(@PathVariable String tenantId) {
        TenantContext context = TenantContextHolder.get();
        if (context == null || !tenantId.equals(context.getTenantId())) {
            throw new IllegalArgumentException("tenant resource tree is outside the trusted scope");
        }
        return tenantResourceTreeApplicationService.get(tenantId);
    }
}
