package com.qinyadan.risk.control.platform.api;

import com.qinyadan.risk.control.platform.application.PlatformTenantApplicationService;
import com.qinyadan.risk.control.tenant.api.CreateTenantRequest;
import com.qinyadan.risk.platform.context.PlatformContextHolder;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/platform/tenants")
@RequiredArgsConstructor
public class PlatformTenantController {
    private final PlatformTenantApplicationService service;

    @GetMapping
    @RequirePlatformPermission("platform.tenant.read")
    public PlatformTenantPageView list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize) {
        return service.list(keyword, status, page, pageSize);
    }

    @GetMapping("/{tenantId}")
    @RequirePlatformPermission("platform.tenant.read")
    public PlatformTenantView get(@PathVariable String tenantId) {
        return service.get(tenantId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @RequirePlatformPermission("platform.tenant.write")
    public PlatformTenantView create(
            @RequestBody CreateTenantRequest request,
            @RequestHeader("X-Request-Id") String requestId,
            @RequestHeader(value = "X-Trace-Id", required = false) String traceId) {
        return service.create(request, PlatformContextHolder.require(), requestId, traceId);
    }

    @PostMapping("/{tenantId}/lifecycle-tasks")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @RequirePlatformPermission("platform.tenant.lifecycle")
    public PlatformTenantLifecycleView lifecycle(
            @PathVariable String tenantId,
            @RequestBody PlatformTenantLifecycleRequest request,
            @RequestHeader("X-Request-Id") String requestId,
            @RequestHeader(value = "X-Trace-Id", required = false) String traceId) {
        return service.lifecycle(
                tenantId, request, PlatformContextHolder.require(), requestId, traceId);
    }
}
