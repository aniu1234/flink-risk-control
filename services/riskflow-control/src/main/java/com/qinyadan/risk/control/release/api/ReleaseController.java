package com.qinyadan.risk.control.release.api;

import com.qinyadan.risk.control.identity.api.RequirePermission;
import com.qinyadan.risk.control.release.api.ReleaseViews.ReleaseView;
import com.qinyadan.risk.control.release.api.ReleaseViews.RuntimeAckView;
import com.qinyadan.risk.control.release.api.ReleaseViews.SnapshotView;
import com.qinyadan.risk.control.release.application.ReleaseApplicationService;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping(
        "/api/v1/tenants/{tenantId}/workspaces/{workspaceId}/apps/{appId}/environments/{environmentId}/releases")
public class ReleaseController {
    private final ReleaseApplicationService releaseService;

    public ReleaseController(ReleaseApplicationService releaseService) {
        this.releaseService = releaseService;
    }

    @GetMapping
    @RequirePermission("release.read")
    public List<ReleaseView> list(
            @PathVariable String tenantId,
            @PathVariable String workspaceId,
            @PathVariable String appId,
            @PathVariable String environmentId) {
        return releaseService.listReleases(tenantId, workspaceId, appId, environmentId);
    }

    @PostMapping
    @RequirePermission("release.write")
    public ResponseEntity<ReleaseView> create(
            @PathVariable String tenantId,
            @PathVariable String workspaceId,
            @PathVariable String appId,
            @PathVariable String environmentId,
            @RequestBody CreateReleaseRequest request,
            @RequestHeader(value = "X-Operator-Id", required = false) String operatorId,
            @RequestHeader(value = "X-Request-Id", required = false) String requestId,
            @RequestHeader(value = "X-Trace-Id", required = false) String traceId) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(
                        releaseService.create(
                                tenantId,
                                workspaceId,
                                appId,
                                environmentId,
                                request,
                                operatorId,
                                requestId,
                                traceId));
    }

    @PostMapping("/{releaseId}/validate")
    @RequirePermission("release.validate")
    public ReleaseView validate(
            @PathVariable String tenantId,
            @PathVariable String workspaceId,
            @PathVariable String appId,
            @PathVariable String environmentId,
            @PathVariable String releaseId,
            @RequestHeader(value = "X-Operator-Id", required = false) String operatorId,
            @RequestHeader(value = "X-Request-Id", required = false) String requestId,
            @RequestHeader(value = "X-Trace-Id", required = false) String traceId) {
        return releaseService.validate(
                tenantId,
                workspaceId,
                appId,
                environmentId,
                releaseId,
                operatorId,
                requestId,
                traceId);
    }

    @PostMapping("/{releaseId}/deploy")
    @RequirePermission("release.deploy")
    public ReleaseView deploy(
            @PathVariable String tenantId,
            @PathVariable String workspaceId,
            @PathVariable String appId,
            @PathVariable String environmentId,
            @PathVariable String releaseId,
            @RequestHeader(value = "X-Operator-Id", required = false) String operatorId,
            @RequestHeader(value = "X-Request-Id", required = false) String requestId,
            @RequestHeader(value = "X-Trace-Id", required = false) String traceId) {
        return releaseService.deploy(
                tenantId,
                workspaceId,
                appId,
                environmentId,
                releaseId,
                operatorId,
                requestId,
                traceId);
    }

    @PostMapping("/{releaseId}/ack")
    public ReleaseView acknowledge(
            @PathVariable String tenantId,
            @PathVariable String workspaceId,
            @PathVariable String appId,
            @PathVariable String environmentId,
            @PathVariable String releaseId,
            @RequestBody ReleaseAckRequest request,
            @RequestHeader(value = "X-Request-Id", required = false) String requestId,
            @RequestHeader(value = "X-Trace-Id", required = false) String traceId) {
        return releaseService.acknowledge(
                tenantId,
                workspaceId,
                appId,
                environmentId,
                releaseId,
                request,
                requestId,
                traceId);
    }

    @GetMapping("/{releaseId}/snapshot")
    @RequirePermission("release.read")
    public SnapshotView snapshot(
            @PathVariable String tenantId,
            @PathVariable String workspaceId,
            @PathVariable String appId,
            @PathVariable String environmentId,
            @PathVariable String releaseId) {
        return releaseService.getSnapshot(tenantId, workspaceId, appId, environmentId, releaseId);
    }

    @GetMapping("/{releaseId}/acks")
    @RequirePermission("release.read")
    public List<RuntimeAckView> runtimeAcks(
            @PathVariable String tenantId,
            @PathVariable String workspaceId,
            @PathVariable String appId,
            @PathVariable String environmentId,
            @PathVariable String releaseId) {
        return releaseService.listRuntimeAcks(
                tenantId, workspaceId, appId, environmentId, releaseId);
    }
}
