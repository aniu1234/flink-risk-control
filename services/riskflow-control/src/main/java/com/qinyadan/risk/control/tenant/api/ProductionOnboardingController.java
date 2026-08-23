package com.qinyadan.risk.control.tenant.api;

import com.qinyadan.risk.control.identity.api.RequirePermission;
import com.qinyadan.risk.control.tenant.application.ProductionOnboardingApplicationService;
import com.qinyadan.risk.platform.context.TenantContextHolder;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/tenants/{tenantId}/production-onboardings")
public class ProductionOnboardingController {
    private final ProductionOnboardingApplicationService service;

    public ProductionOnboardingController(ProductionOnboardingApplicationService service) {
        this.service = service;
    }

    @PostMapping
    @RequirePermission("release.deploy")
    public ResponseEntity<ProductionOnboardingView> create(
            @PathVariable String tenantId,
            @RequestBody CreateProductionOnboardingRequest request,
            @RequestHeader(value = "X-Request-Id", required = false) String requestId,
            @RequestHeader(value = "X-Trace-Id", required = false) String traceId) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(
                        service.create(
                                tenantId,
                                request,
                                TenantContextHolder.require().getSubjectId(),
                                requestId,
                                traceId));
    }

    @GetMapping
    @RequirePermission("tenant.read")
    public List<ProductionOnboardingView> list(@PathVariable String tenantId) {
        return service.list(tenantId);
    }

    @GetMapping("/{taskId}")
    @RequirePermission("tenant.read")
    public ProductionOnboardingView get(
            @PathVariable String tenantId, @PathVariable String taskId) {
        return service.get(tenantId, taskId);
    }

    @PostMapping("/{taskId}/approve")
    @RequirePermission("tenant.write")
    public ProductionOnboardingView approve(
            @PathVariable String tenantId,
            @PathVariable String taskId,
            @RequestBody(required = false) ProductionOnboardingDecisionRequest request,
            @RequestHeader(value = "X-Request-Id", required = false) String requestId,
            @RequestHeader(value = "X-Trace-Id", required = false) String traceId) {
        return service.approve(
                tenantId,
                taskId,
                TenantContextHolder.require().getSubjectId(),
                request == null ? null : request.comment(),
                requestId,
                traceId);
    }

    @PostMapping("/{taskId}/reject")
    @RequirePermission("tenant.write")
    public ProductionOnboardingView reject(
            @PathVariable String tenantId,
            @PathVariable String taskId,
            @RequestBody ProductionOnboardingDecisionRequest request,
            @RequestHeader(value = "X-Request-Id", required = false) String requestId,
            @RequestHeader(value = "X-Trace-Id", required = false) String traceId) {
        return service.reject(
                tenantId,
                taskId,
                TenantContextHolder.require().getSubjectId(),
                request == null ? null : request.comment(),
                requestId,
                traceId);
    }
}
