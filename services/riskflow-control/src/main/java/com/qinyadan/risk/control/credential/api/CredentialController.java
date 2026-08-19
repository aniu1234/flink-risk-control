package com.qinyadan.risk.control.credential.api;

import com.qinyadan.risk.control.credential.application.CredentialApplicationService;
import com.qinyadan.risk.control.identity.api.RequirePermission;
import com.qinyadan.risk.platform.context.TenantContext;
import com.qinyadan.risk.platform.context.TenantContextHolder;
import java.util.List;
import lombok.RequiredArgsConstructor;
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
@RequiredArgsConstructor
@RequestMapping(
        "/api/v1/tenants/{tenantId}/workspaces/{workspaceId}/applications/{appId}/environments/{environmentId}/credentials")
public class CredentialController {
    private final CredentialApplicationService credentialApplicationService;

    @PostMapping
    @RequirePermission("credential.write")
    public ResponseEntity<CredentialSecretView> create(
            @PathVariable String tenantId,
            @PathVariable String workspaceId,
            @PathVariable String appId,
            @PathVariable String environmentId,
            @RequestBody CreateCredentialRequest request,
            @RequestHeader("X-Request-Id") String requestId,
            @RequestHeader(value = "X-Trace-Id", required = false) String traceId) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(
                        credentialApplicationService.create(
                                context(),
                                tenantId,
                                workspaceId,
                                appId,
                                environmentId,
                                request,
                                requestId,
                                traceId));
    }

    @GetMapping
    @RequirePermission("credential.read")
    public List<CredentialView> list(
            @PathVariable String tenantId,
            @PathVariable String workspaceId,
            @PathVariable String appId,
            @PathVariable String environmentId) {
        return credentialApplicationService.list(
                context(), tenantId, workspaceId, appId, environmentId);
    }

    @PostMapping("/{credentialId}/rotate")
    @RequirePermission("credential.rotate")
    public CredentialSecretView rotate(
            @PathVariable String tenantId,
            @PathVariable String workspaceId,
            @PathVariable String appId,
            @PathVariable String environmentId,
            @PathVariable String credentialId,
            @RequestBody RotateCredentialRequest request,
            @RequestHeader("X-Request-Id") String requestId,
            @RequestHeader(value = "X-Trace-Id", required = false) String traceId) {
        return credentialApplicationService.rotate(
                context(),
                tenantId,
                workspaceId,
                appId,
                environmentId,
                credentialId,
                request,
                requestId,
                traceId);
    }

    @PostMapping("/{credentialId}/revoke")
    @RequirePermission("credential.revoke")
    public CredentialView revoke(
            @PathVariable String tenantId,
            @PathVariable String workspaceId,
            @PathVariable String appId,
            @PathVariable String environmentId,
            @PathVariable String credentialId,
            @RequestBody RevokeCredentialRequest request,
            @RequestHeader("X-Request-Id") String requestId,
            @RequestHeader(value = "X-Trace-Id", required = false) String traceId) {
        return credentialApplicationService.revoke(
                context(),
                tenantId,
                workspaceId,
                appId,
                environmentId,
                credentialId,
                request,
                requestId,
                traceId);
    }

    private static TenantContext context() {
        TenantContext context = TenantContextHolder.get();
        if (context == null) throw new IllegalStateException("trusted tenant context is required");
        return context;
    }
}
