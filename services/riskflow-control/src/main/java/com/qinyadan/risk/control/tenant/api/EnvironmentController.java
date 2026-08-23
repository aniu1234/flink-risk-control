package com.qinyadan.risk.control.tenant.api;

import com.qinyadan.risk.control.identity.api.RequirePermission;
import com.qinyadan.risk.control.tenant.application.EnvironmentApplicationService;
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
@RequestMapping(
        "/api/v1/tenants/{tenantId}/workspaces/{workspaceId}/applications/{appId}/environments")
public class EnvironmentController {
    private final EnvironmentApplicationService environmentApplicationService;

    public EnvironmentController(EnvironmentApplicationService environmentApplicationService) {
        this.environmentApplicationService = environmentApplicationService;
    }

    @PostMapping
    @RequirePermission("tenant.write")
    public ResponseEntity<EnvironmentView> create(
            @PathVariable String tenantId,
            @PathVariable String workspaceId,
            @PathVariable String appId,
            @RequestBody CreateEnvironmentRequest request,
            @RequestHeader(value = "X-Request-Id", required = false) String requestId,
            @RequestHeader(value = "X-Trace-Id", required = false) String traceId) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(
                        environmentApplicationService.create(
                                tenantId,
                                workspaceId,
                                appId,
                                request,
                                TenantContextHolder.require().getSubjectId(),
                                requestId,
                                traceId));
    }

    @GetMapping("/{environmentId}")
    @RequirePermission("tenant.read")
    public EnvironmentView get(
            @PathVariable String tenantId,
            @PathVariable String workspaceId,
            @PathVariable String appId,
            @PathVariable String environmentId) {
        return environmentApplicationService.get(tenantId, workspaceId, appId, environmentId);
    }

    @GetMapping
    @RequirePermission("tenant.read")
    public List<EnvironmentView> list(
            @PathVariable String tenantId,
            @PathVariable String workspaceId,
            @PathVariable String appId) {
        return environmentApplicationService.list(tenantId, workspaceId, appId);
    }
}
