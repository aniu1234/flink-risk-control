package com.qinyadan.risk.control.tenant.api;

import com.qinyadan.risk.control.identity.api.RequirePermission;
import com.qinyadan.risk.control.identity.api.RequireStepUp;
import com.qinyadan.risk.control.tenant.application.TenantLifecycleApplicationService;
import com.qinyadan.risk.platform.context.TenantContext;
import com.qinyadan.risk.platform.context.TenantContextHolder;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/tenants/{tenantId}/lifecycle-tasks")
@RequiredArgsConstructor
public class TenantLifecycleController {
    private final TenantLifecycleApplicationService service;

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    @RequirePermission("tenant.write")
    @RequireStepUp("TENANT_LIFECYCLE")
    public TenantLifecycleTaskView create(@PathVariable String tenantId,
                                          @RequestBody CreateTenantLifecycleRequest request,
                                          @RequestHeader("X-Request-ID") String requestId,
                                          @RequestHeader(value = "X-Trace-ID", required = false) String traceId) {
        TenantContext context = TenantContextHolder.get();
        return service.create(tenantId, request, context, requestId, traceId);
    }

    @GetMapping
    @RequirePermission("tenant.read")
    public List<TenantLifecycleTaskView> list(@PathVariable String tenantId) {
        return service.list(tenantId, TenantContextHolder.get());
    }

    @GetMapping("/{taskId}")
    @RequirePermission("tenant.read")
    public TenantLifecycleTaskView get(@PathVariable String tenantId, @PathVariable String taskId) {
        return service.get(tenantId, taskId, TenantContextHolder.get());
    }
}
