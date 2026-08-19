package com.qinyadan.risk.control.identity.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.qinyadan.risk.control.identity.api.AcceptInvitationRequest;
import com.qinyadan.risk.control.identity.api.CreateInvitationRequest;
import com.qinyadan.risk.control.identity.api.InvitationView;
import com.qinyadan.risk.control.identity.api.MemberView;
import com.qinyadan.risk.control.identity.infrastructure.JwtTokenService;
import com.qinyadan.risk.control.identity.infrastructure.TenantMemberEntity;
import com.qinyadan.risk.control.identity.infrastructure.TenantMemberMapper;
import com.qinyadan.risk.platform.id.RiskIds;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InvitationApplicationService {
    private static final long DEFAULT_TTL_SECONDS = 172800;
    private static final long MAX_TTL_SECONDS = 604800;

    private final TenantMemberMapper tenantMemberMapper;
    private final TenantMemberApplicationService tenantMemberApplicationService;
    private final JwtTokenService jwtTokenService;

    public InvitationApplicationService(
            TenantMemberMapper tenantMemberMapper,
            TenantMemberApplicationService tenantMemberApplicationService,
            JwtTokenService jwtTokenService) {
        this.tenantMemberMapper = tenantMemberMapper;
        this.tenantMemberApplicationService = tenantMemberApplicationService;
        this.jwtTokenService = jwtTokenService;
    }

    @Transactional
    public InvitationView create(
            String tenantId,
            String memberId,
            CreateInvitationRequest request,
            String operatorId,
            String requestId,
            String traceId) {
        long ttl =
                request == null || request.expiresInSeconds() == null
                        ? DEFAULT_TTL_SECONDS
                        : request.expiresInSeconds();
        if (ttl < 300 || ttl > MAX_TTL_SECONDS) {
            throw new IllegalArgumentException("expiresInSeconds must be between 300 and 604800");
        }
        TenantMemberEntity member = find(tenantId, memberId);
        if (!"PENDING".equals(member.getStatus())) {
            throw new IllegalStateException("invitation can only be created for PENDING member");
        }
        JwtTokenService.IssuedToken token =
                jwtTokenService.issueInvitation(
                        member.getMemberId(), member.getTenantId(), member.getMemberEmail(), ttl);
        member.setExpiredAt(LocalDateTime.ofInstant(token.expiresAt(), ZoneId.systemDefault()));
        member.setUpdatedAt(LocalDateTime.now());
        member.setUpdatedBy(operatorId);
        member.setRequestId(defaultValue(requestId, RiskIds.requestId()));
        member.setTraceId(defaultValue(traceId, member.getRequestId()));
        tenantMemberMapper.updateById(member);
        return new InvitationView(
                token.value(),
                member.getMemberId(),
                member.getTenantId(),
                member.getMemberEmail(),
                ttl);
    }

    @Transactional
    public MemberView accept(AcceptInvitationRequest request) {
        if (request == null) throw new IllegalArgumentException("request must not be null");
        require(request.invitationToken(), "invitationToken");
        require(request.identityProvider(), "identityProvider");
        require(request.providerSubject(), "providerSubject");

        JwtTokenService.VerifiedInvitation invitation =
                jwtTokenService.verifyInvitation(request.invitationToken());
        TenantMemberEntity member = find(invitation.tenantId(), invitation.memberId());
        if (!"PENDING".equals(member.getStatus())) {
            throw new IllegalStateException("invitation has already been consumed");
        }
        if (member.getExpiredAt() != null && member.getExpiredAt().isBefore(LocalDateTime.now())) {
            throw new IllegalStateException("invitation has expired");
        }
        if (!member.getMemberEmail().equalsIgnoreCase(invitation.email())) {
            throw new IllegalArgumentException("invitation email does not match member");
        }

        LocalDateTime now = LocalDateTime.now();
        member.setStatus("ACTIVE");
        member.setJoinedAt(now);
        member.setIdentityProvider(request.identityProvider().trim());
        member.setProviderSubject(request.providerSubject().trim());
        member.setUpdatedAt(now);
        member.setUpdatedBy(member.getUserId());
        member.setRowVersion(member.getRowVersion() == null ? 1L : member.getRowVersion() + 1L);
        tenantMemberMapper.updateById(member);
        return tenantMemberApplicationService.get(member.getTenantId(), member.getMemberId());
    }

    private TenantMemberEntity find(String tenantId, String memberId) {
        TenantMemberEntity member =
                tenantMemberMapper.selectOne(
                        new LambdaQueryWrapper<TenantMemberEntity>()
                                .eq(TenantMemberEntity::getTenantId, tenantId)
                                .eq(TenantMemberEntity::getMemberId, memberId)
                                .eq(TenantMemberEntity::getRowStatus, "ACTIVE")
                                .last("LIMIT 1"));
        if (member == null)
            throw new IllegalArgumentException("member not found in tenant scope: " + memberId);
        return member;
    }

    private static void require(String value, String field) {
        if (value == null || value.isBlank())
            throw new IllegalArgumentException(field + " must not be blank");
    }

    private static String defaultValue(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }
}
