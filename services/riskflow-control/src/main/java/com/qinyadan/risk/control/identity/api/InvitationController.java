package com.qinyadan.risk.control.identity.api;

import com.qinyadan.risk.control.identity.application.InvitationApplicationService;
import com.qinyadan.risk.platform.context.TenantContextHolder;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class InvitationController {
    private final InvitationApplicationService invitationApplicationService;

    public InvitationController(InvitationApplicationService invitationApplicationService) {
        this.invitationApplicationService = invitationApplicationService;
    }

    @PostMapping("/api/v1/tenants/{tenantId}/members/{memberId}/invitation")
    @RequirePermission("identity.member.invite")
    public ResponseEntity<InvitationView> create(
            @PathVariable String tenantId,
            @PathVariable String memberId,
            @RequestBody(required = false) CreateInvitationRequest request,
            @RequestHeader(value = "X-Request-Id", required = false) String requestId,
            @RequestHeader(value = "X-Trace-Id", required = false) String traceId) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(
                        invitationApplicationService.create(
                                tenantId,
                                memberId,
                                request,
                                TenantContextHolder.require().getSubjectId(),
                                requestId,
                                traceId));
    }

    @PostMapping("/api/v1/auth/invitations/accept")
    public MemberView accept(@RequestBody AcceptInvitationRequest request) {
        return invitationApplicationService.accept(request);
    }
}
