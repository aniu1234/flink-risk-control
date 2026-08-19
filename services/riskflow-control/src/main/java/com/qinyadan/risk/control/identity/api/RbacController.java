package com.qinyadan.risk.control.identity.api;

import com.qinyadan.risk.control.identity.application.RbacApplicationService;
import com.qinyadan.risk.control.identity.application.RbacBindingApplicationService;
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
@RequestMapping("/api/v1/tenants/{tenantId}")
public class RbacController {
    private final RbacApplicationService rbacApplicationService;
    private final RbacBindingApplicationService rbacBindingApplicationService;

    public RbacController(
            RbacApplicationService rbacApplicationService,
            RbacBindingApplicationService rbacBindingApplicationService) {
        this.rbacApplicationService = rbacApplicationService;
        this.rbacBindingApplicationService = rbacBindingApplicationService;
    }

    @PostMapping("/roles")
    public ResponseEntity<RoleView> createRole(
            @PathVariable String tenantId,
            @RequestBody CreateRoleRequest request,
            @RequestHeader(value = "X-Operator-Id", required = false) String operatorId,
            @RequestHeader(value = "X-Request-Id", required = false) String requestId,
            @RequestHeader(value = "X-Trace-Id", required = false) String traceId) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(
                        rbacApplicationService.createRole(
                                tenantId, request, operatorId, requestId, traceId));
    }

    @PostMapping("/permissions")
    public ResponseEntity<PermissionView> createPermission(
            @PathVariable String tenantId,
            @RequestBody CreatePermissionRequest request,
            @RequestHeader(value = "X-Operator-Id", required = false) String operatorId,
            @RequestHeader(value = "X-Request-Id", required = false) String requestId,
            @RequestHeader(value = "X-Trace-Id", required = false) String traceId) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(
                        rbacApplicationService.createPermission(
                                tenantId, request, operatorId, requestId, traceId));
    }

    @GetMapping("/roles/{roleId}")
    public RoleView getRole(@PathVariable String tenantId, @PathVariable String roleId) {
        return rbacApplicationService.getRole(tenantId, roleId);
    }

    @PostMapping("/roles/{roleId}/permissions/{permissionId}")
    public ResponseEntity<Void> bindPermission(
            @PathVariable String tenantId,
            @PathVariable String roleId,
            @PathVariable String permissionId,
            @RequestHeader(value = "X-Operator-Id", required = false) String operatorId,
            @RequestHeader(value = "X-Request-Id", required = false) String requestId,
            @RequestHeader(value = "X-Trace-Id", required = false) String traceId) {
        rbacBindingApplicationService.bindPermission(
                tenantId, roleId, permissionId, operatorId, requestId, traceId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/members/{memberId}/roles/{roleId}")
    public ResponseEntity<Void> bindMemberRole(
            @PathVariable String tenantId,
            @PathVariable String memberId,
            @PathVariable String roleId,
            @RequestBody(required = false) BindMemberRoleRequest request,
            @RequestHeader(value = "X-Operator-Id", required = false) String operatorId,
            @RequestHeader(value = "X-Request-Id", required = false) String requestId,
            @RequestHeader(value = "X-Trace-Id", required = false) String traceId) {
        rbacBindingApplicationService.bindMemberRole(
                tenantId, memberId, roleId, request, operatorId, requestId, traceId);
        return ResponseEntity.noContent().build();
    }
}
