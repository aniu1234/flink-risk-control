package com.qinyadan.risk.control.tenant.api;

import com.qinyadan.risk.control.identity.api.RequirePermission;
import com.qinyadan.risk.control.tenant.application.WorkspaceApplicationService;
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
@RequestMapping("/api/v1/tenants/{tenantId}/workspaces")
public class WorkspaceController {
    private final WorkspaceApplicationService workspaceApplicationService;

    public WorkspaceController(WorkspaceApplicationService workspaceApplicationService) {
        this.workspaceApplicationService = workspaceApplicationService;
    }

    @PostMapping
    @RequirePermission("tenant.write")
    public ResponseEntity<WorkspaceView> create(
            @PathVariable String tenantId,
            @RequestBody CreateWorkspaceRequest request,
            @RequestHeader(value = "X-Request-Id", required = false) String requestId,
            @RequestHeader(value = "X-Trace-Id", required = false) String traceId) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(
                        workspaceApplicationService.create(
                                tenantId,
                                request,
                                TenantContextHolder.require().getSubjectId(),
                                requestId,
                                traceId));
    }

    @GetMapping("/{workspaceId}")
    @RequirePermission("tenant.read")
    public WorkspaceView get(@PathVariable String tenantId, @PathVariable String workspaceId) {
        return workspaceApplicationService.get(tenantId, workspaceId);
    }

    @GetMapping
    @RequirePermission("tenant.read")
    public List<WorkspaceView> list(@PathVariable String tenantId) {
        return workspaceApplicationService.list(tenantId);
    }
}
