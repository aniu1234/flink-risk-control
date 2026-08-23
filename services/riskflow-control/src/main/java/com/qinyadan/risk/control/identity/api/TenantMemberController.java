package com.qinyadan.risk.control.identity.api;

import com.qinyadan.risk.control.identity.application.TenantMemberApplicationService;
import com.qinyadan.risk.platform.context.TenantContextHolder;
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
@RequestMapping("/api/v1/tenants/{tenantId}/members")
public class TenantMemberController {
    private final TenantMemberApplicationService tenantMemberApplicationService;

    public TenantMemberController(TenantMemberApplicationService tenantMemberApplicationService) {
        this.tenantMemberApplicationService = tenantMemberApplicationService;
    }

    @PostMapping
    @RequirePermission("identity.member.write")
    public ResponseEntity<MemberView> create(
            @PathVariable String tenantId,
            @RequestBody CreateMemberRequest request,
            @RequestHeader(value = "X-Request-Id", required = false) String requestId,
            @RequestHeader(value = "X-Trace-Id", required = false) String traceId) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(
                        tenantMemberApplicationService.create(
                                tenantId,
                                request,
                                TenantContextHolder.require().getSubjectId(),
                                requestId,
                                traceId));
    }

    @GetMapping("/{memberId}")
    @RequirePermission("identity.member.read")
    public MemberView get(@PathVariable String tenantId, @PathVariable String memberId) {
        return tenantMemberApplicationService.get(tenantId, memberId);
    }

    @PostMapping("/{memberId}/activate")
    @RequirePermission("identity.member.activate")
    public MemberView activate(
            @PathVariable String tenantId,
            @PathVariable String memberId,
            @RequestHeader(value = "X-Request-Id", required = false) String requestId,
            @RequestHeader(value = "X-Trace-Id", required = false) String traceId) {
        return tenantMemberApplicationService.activate(
                tenantId,
                memberId,
                TenantContextHolder.require().getSubjectId(),
                requestId,
                traceId);
    }
}
