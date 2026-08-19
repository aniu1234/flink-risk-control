package com.qinyadan.risk.control.identity.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.qinyadan.risk.control.identity.api.CreateMemberRequest;
import com.qinyadan.risk.control.identity.api.MemberView;
import com.qinyadan.risk.control.identity.infrastructure.PlatformUserEntity;
import com.qinyadan.risk.control.identity.infrastructure.PlatformUserMapper;
import com.qinyadan.risk.control.identity.infrastructure.TenantMemberEntity;
import com.qinyadan.risk.control.identity.infrastructure.TenantMemberMapper;
import com.qinyadan.risk.control.tenant.application.TenantApplicationService;
import com.qinyadan.risk.control.tenant.application.WorkspaceApplicationService;
import com.qinyadan.risk.platform.id.RiskIds;
import java.time.LocalDateTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TenantMemberApplicationService {
    private final TenantApplicationService tenantApplicationService;
    private final WorkspaceApplicationService workspaceApplicationService;
    private final PlatformUserMapper platformUserMapper;
    private final TenantMemberMapper tenantMemberMapper;

    public TenantMemberApplicationService(
            TenantApplicationService tenantApplicationService,
            WorkspaceApplicationService workspaceApplicationService,
            PlatformUserMapper platformUserMapper,
            TenantMemberMapper tenantMemberMapper) {
        this.tenantApplicationService = tenantApplicationService;
        this.workspaceApplicationService = workspaceApplicationService;
        this.platformUserMapper = platformUserMapper;
        this.tenantMemberMapper = tenantMemberMapper;
    }

    @Transactional
    public MemberView create(
            String tenantId,
            CreateMemberRequest request,
            String operatorId,
            String requestId,
            String traceId) {
        tenantApplicationService.get(tenantId);
        validate(request);
        if (request.workspaceId() != null && !request.workspaceId().isBlank()) {
            workspaceApplicationService.get(tenantId, request.workspaceId());
        }

        PlatformUserEntity user =
                platformUserMapper.selectOne(
                        new LambdaQueryWrapper<PlatformUserEntity>()
                                .eq(PlatformUserEntity::getEmail, request.email().trim())
                                .eq(PlatformUserEntity::getRowStatus, "ACTIVE")
                                .last("LIMIT 1"));
        if (user == null) {
            user = createUser(request, operatorId, requestId, traceId);
            platformUserMapper.insert(user);
        }

        TenantMemberEntity existing =
                tenantMemberMapper.selectOne(
                        new LambdaQueryWrapper<TenantMemberEntity>()
                                .eq(TenantMemberEntity::getTenantId, tenantId)
                                .eq(TenantMemberEntity::getUserId, user.getUserId())
                                .eq(TenantMemberEntity::getRowStatus, "ACTIVE")
                                .last("LIMIT 1"));
        if (existing != null) {
            throw new IllegalArgumentException("user is already a member of tenant: " + tenantId);
        }

        TenantMemberEntity member = new TenantMemberEntity();
        member.setMemberId(RiskIds.memberId());
        member.setTenantId(tenantId);
        member.setUserId(user.getUserId());
        member.setWorkspaceId(request.workspaceId());
        member.setMemberName(
                defaultValue(request.memberName(), user.getDisplayName(), request.email()));
        member.setMemberEmail(request.email().trim());
        member.setMemberType(defaultValue(request.memberType(), null, "HUMAN"));
        member.setStatus("PENDING");
        member.setInvitedAt(LocalDateTime.now());
        member.setIdentityProvider("native");
        member.setMfaEnforced(false);
        member.setRowStatus("ACTIVE");
        member.setCreatedAt(LocalDateTime.now());
        member.setUpdatedAt(member.getCreatedAt());
        member.setCreatedBy(operatorId);
        member.setUpdatedBy(operatorId);
        member.setRowVersion(1L);
        member.setRequestId(requestId);
        member.setTraceId(traceId);
        member.setSourceRequestId(requestId);

        tenantMemberMapper.insert(member);
        return toView(member);
    }

    @Transactional(readOnly = true)
    public MemberView get(String tenantId, String memberId) {
        TenantMemberEntity member =
                tenantMemberMapper.selectOne(
                        new LambdaQueryWrapper<TenantMemberEntity>()
                                .eq(TenantMemberEntity::getTenantId, tenantId)
                                .eq(TenantMemberEntity::getMemberId, memberId)
                                .eq(TenantMemberEntity::getRowStatus, "ACTIVE")
                                .last("LIMIT 1"));
        if (member == null) {
            throw new IllegalArgumentException("member not found in tenant scope: " + memberId);
        }
        return toView(member);
    }

    @Transactional
    public MemberView activate(
            String tenantId, String memberId, String operatorId, String requestId, String traceId) {
        TenantMemberEntity member =
                tenantMemberMapper.selectOne(
                        new LambdaQueryWrapper<TenantMemberEntity>()
                                .eq(TenantMemberEntity::getTenantId, tenantId)
                                .eq(TenantMemberEntity::getMemberId, memberId)
                                .eq(TenantMemberEntity::getRowStatus, "ACTIVE")
                                .last("LIMIT 1"));
        if (member == null) {
            throw new IllegalArgumentException("member not found in tenant scope: " + memberId);
        }
        if ("DISABLED".equals(member.getStatus()) || "EXPIRED".equals(member.getStatus())) {
            throw new IllegalStateException(
                    "member cannot be activated from status: " + member.getStatus());
        }
        if (!"ACTIVE".equals(member.getStatus())) {
            LocalDateTime now = LocalDateTime.now();
            member.setStatus("ACTIVE");
            member.setJoinedAt(now);
            member.setUpdatedAt(now);
            member.setUpdatedBy(operatorId);
            member.setRowVersion(member.getRowVersion() == null ? 1L : member.getRowVersion() + 1L);
            member.setRequestId(requestId);
            member.setTraceId(traceId);
            tenantMemberMapper.updateById(member);
        }
        return toView(member);
    }

    private static PlatformUserEntity createUser(
            CreateMemberRequest request, String operatorId, String requestId, String traceId) {
        PlatformUserEntity user = new PlatformUserEntity();
        user.setUserId(RiskIds.userId());
        user.setTenantBindRequired(false);
        user.setEmail(request.email().trim());
        user.setPasswordVersion(1);
        user.setMfaEnabled(false);
        user.setDisplayName(defaultValue(request.memberName(), null, request.email()));
        user.setStatus("ACTIVE");
        user.setIdentityProvider("native");
        user.setRowStatus("ACTIVE");
        user.setCreatedAt(LocalDateTime.now());
        user.setUpdatedAt(user.getCreatedAt());
        user.setCreatedBy(operatorId);
        user.setUpdatedBy(operatorId);
        user.setRowVersion(1L);
        user.setRequestId(requestId);
        user.setTraceId(traceId);
        user.setSourceRequestId(requestId);
        return user;
    }

    private static void validate(CreateMemberRequest request) {
        if (request == null || request.email() == null || request.email().isBlank()) {
            throw new IllegalArgumentException("email must not be blank");
        }
        if (!request.email().matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
            throw new IllegalArgumentException("email format is invalid");
        }
        if (request.memberType() != null
                && !request.memberType().equals("HUMAN")
                && !request.memberType().equals("SERVICE")) {
            throw new IllegalArgumentException("memberType must be HUMAN or SERVICE");
        }
    }

    private static String defaultValue(String primary, String secondary, String fallback) {
        if (primary != null && !primary.isBlank()) return primary.trim();
        if (secondary != null && !secondary.isBlank()) return secondary.trim();
        return fallback;
    }

    private static MemberView toView(TenantMemberEntity member) {
        return new MemberView(
                member.getMemberId(),
                member.getTenantId(),
                member.getUserId(),
                member.getWorkspaceId(),
                member.getMemberName(),
                member.getMemberEmail(),
                member.getMemberType(),
                member.getStatus(),
                member.getInvitedAt(),
                member.getJoinedAt());
    }
}
