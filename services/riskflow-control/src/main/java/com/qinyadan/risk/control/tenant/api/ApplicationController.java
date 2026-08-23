package com.qinyadan.risk.control.tenant.api;

import com.qinyadan.risk.control.identity.api.RequirePermission;
import com.qinyadan.risk.control.tenant.application.ApplicationApplicationService;
import com.qinyadan.risk.platform.context.TenantContextHolder;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/tenants/{tenantId}/workspaces/{workspaceId}/applications")
public class ApplicationController {
    private final ApplicationApplicationService applicationApplicationService;

    public ApplicationController(ApplicationApplicationService applicationApplicationService) {
        this.applicationApplicationService = applicationApplicationService;
    }

    @PostMapping
    @RequirePermission("tenant.write")
    public ResponseEntity<ApplicationView> create(
            @PathVariable String tenantId,
            @PathVariable String workspaceId,
            @RequestBody CreateApplicationRequest request,
            @RequestHeader(value = "X-Request-Id", required = false) String requestId,
            @RequestHeader(value = "X-Trace-Id", required = false) String traceId) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(
                        applicationApplicationService.create(
                                tenantId,
                                workspaceId,
                                request,
                                TenantContextHolder.require().getSubjectId(),
                                requestId,
                                traceId));
    }

    @GetMapping("/{appId}")
    @RequirePermission("tenant.read")
    public ApplicationView get(
            @PathVariable String tenantId,
            @PathVariable String workspaceId,
            @PathVariable String appId) {
        return applicationApplicationService.get(tenantId, workspaceId, appId);
    }

    @GetMapping
    @RequirePermission("tenant.read")
    public List<ApplicationView> list(
            @PathVariable String tenantId, @PathVariable String workspaceId) {
        return applicationApplicationService.list(tenantId, workspaceId);
    }
}
