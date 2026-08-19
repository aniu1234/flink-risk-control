package com.qinyadan.risk.control.identity.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.qinyadan.risk.control.identity.api.AvailableScopesView;
import com.qinyadan.risk.control.identity.infrastructure.TenantMemberEntity;
import com.qinyadan.risk.control.identity.infrastructure.TenantMemberMapper;
import com.qinyadan.risk.control.tenant.infrastructure.ApplicationEntity;
import com.qinyadan.risk.control.tenant.infrastructure.ApplicationMapper;
import com.qinyadan.risk.control.tenant.infrastructure.EnvironmentEntity;
import com.qinyadan.risk.control.tenant.infrastructure.EnvironmentMapper;
import com.qinyadan.risk.control.tenant.infrastructure.TenantEntity;
import com.qinyadan.risk.control.tenant.infrastructure.TenantMapper;
import com.qinyadan.risk.control.tenant.infrastructure.WorkspaceEntity;
import com.qinyadan.risk.control.tenant.infrastructure.WorkspaceMapper;
import com.qinyadan.risk.platform.context.TenantContext;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AvailableScopeApplicationService {
    private static final Set<String> ACCESSIBLE_TENANT_STATUSES =
            Set.of("TRIAL", "ACTIVE", "RESTRICTED");

    private final TenantMemberMapper tenantMemberMapper;
    private final TenantMapper tenantMapper;
    private final WorkspaceMapper workspaceMapper;
    private final ApplicationMapper applicationMapper;
    private final EnvironmentMapper environmentMapper;

    @Transactional(readOnly = true)
    public AvailableScopesView list(TenantContext currentContext) {
        String userId = currentContext.getSubjectId();
        LocalDateTime now = LocalDateTime.now();
        List<TenantMemberEntity> memberships =
                tenantMemberMapper
                        .selectList(
                                new LambdaQueryWrapper<TenantMemberEntity>()
                                        .eq(TenantMemberEntity::getUserId, userId)
                                        .eq(TenantMemberEntity::getStatus, "ACTIVE")
                                        .eq(TenantMemberEntity::getRowStatus, "ACTIVE"))
                        .stream()
                        .filter(
                                member ->
                                        member.getExpiredAt() == null
                                                || member.getExpiredAt().isAfter(now))
                        .toList();

        if (memberships.isEmpty()) {
            return view(userId, currentContext, List.of());
        }

        Map<String, TenantMemberEntity> membershipByTenant =
                memberships.stream()
                        .collect(
                                Collectors.toMap(
                                        TenantMemberEntity::getTenantId,
                                        Function.identity(),
                                        (left, right) -> left));
        List<TenantEntity> tenants =
                tenantMapper
                        .selectList(
                                new LambdaQueryWrapper<TenantEntity>()
                                        .in(TenantEntity::getTenantId, membershipByTenant.keySet())
                                        .in(TenantEntity::getStatus, ACCESSIBLE_TENANT_STATUSES)
                                        .eq(TenantEntity::getRowStatus, "ACTIVE"))
                        .stream()
                        .filter(tenant -> membershipByTenant.containsKey(tenant.getTenantId()))
                        .filter(tenant -> ACCESSIBLE_TENANT_STATUSES.contains(tenant.getStatus()))
                        .sorted(
                                Comparator.comparing(
                                        TenantEntity::getTenantCode,
                                        Comparator.nullsLast(String::compareTo)))
                        .toList();

        List<AvailableScopesView.TenantScope> tenantScopes =
                tenants.stream()
                        .map(
                                tenant ->
                                        toTenantScope(
                                                tenant,
                                                membershipByTenant.get(tenant.getTenantId()),
                                                currentContext))
                        .toList();
        return view(userId, currentContext, tenantScopes);
    }

    private AvailableScopesView.TenantScope toTenantScope(
            TenantEntity tenant, TenantMemberEntity membership, TenantContext currentContext) {
        LambdaQueryWrapper<WorkspaceEntity> workspaceQuery =
                new LambdaQueryWrapper<WorkspaceEntity>()
                        .eq(WorkspaceEntity::getTenantId, tenant.getTenantId())
                        .eq(WorkspaceEntity::getStatus, "ACTIVE")
                        .eq(WorkspaceEntity::getRowStatus, "ACTIVE");
        if (membership.getWorkspaceId() != null && !membership.getWorkspaceId().isBlank()) {
            workspaceQuery.eq(WorkspaceEntity::getWorkspaceId, membership.getWorkspaceId());
        }
        List<AvailableScopesView.WorkspaceScope> workspaces =
                workspaceMapper.selectList(workspaceQuery).stream()
                        .filter(workspace -> tenant.getTenantId().equals(workspace.getTenantId()))
                        .filter(
                                workspace ->
                                        "ACTIVE".equals(workspace.getStatus())
                                                && "ACTIVE".equals(workspace.getRowStatus()))
                        .filter(
                                workspace ->
                                        membership.getWorkspaceId() == null
                                                || membership.getWorkspaceId().isBlank()
                                                || membership
                                                        .getWorkspaceId()
                                                        .equals(workspace.getWorkspaceId()))
                        .sorted(
                                Comparator.comparing(
                                        WorkspaceEntity::getWorkspaceCode,
                                        Comparator.nullsLast(String::compareTo)))
                        .map(
                                workspace ->
                                        toWorkspaceScope(
                                                tenant.getTenantId(), workspace, currentContext))
                        .toList();
        return new AvailableScopesView.TenantScope(
                tenant.getTenantId(),
                tenant.getTenantCode(),
                displayName(tenant),
                tenant.getStatus(),
                membership.getMemberId(),
                workspaces);
    }

    private AvailableScopesView.WorkspaceScope toWorkspaceScope(
            String tenantId, WorkspaceEntity workspace, TenantContext currentContext) {
        List<AvailableScopesView.ApplicationScope> applications =
                applicationMapper
                        .selectList(
                                new LambdaQueryWrapper<ApplicationEntity>()
                                        .eq(ApplicationEntity::getTenantId, tenantId)
                                        .eq(
                                                ApplicationEntity::getWorkspaceId,
                                                workspace.getWorkspaceId())
                                        .ne(ApplicationEntity::getStatus, "ARCHIVED")
                                        .eq(ApplicationEntity::getRowStatus, "ACTIVE"))
                        .stream()
                        .filter(
                                app ->
                                        tenantId.equals(app.getTenantId())
                                                && workspace
                                                        .getWorkspaceId()
                                                        .equals(app.getWorkspaceId()))
                        .filter(
                                app ->
                                        !"ARCHIVED".equals(app.getStatus())
                                                && "ACTIVE".equals(app.getRowStatus()))
                        .sorted(
                                Comparator.comparing(
                                        ApplicationEntity::getAppCode,
                                        Comparator.nullsLast(String::compareTo)))
                        .map(
                                app ->
                                        toApplicationScope(
                                                tenantId,
                                                workspace.getWorkspaceId(),
                                                app,
                                                currentContext))
                        .toList();
        return new AvailableScopesView.WorkspaceScope(
                workspace.getWorkspaceId(),
                workspace.getWorkspaceCode(),
                workspace.getWorkspaceName(),
                Boolean.TRUE.equals(workspace.getDefaultWorkspace()),
                applications);
    }

    private AvailableScopesView.ApplicationScope toApplicationScope(
            String tenantId,
            String workspaceId,
            ApplicationEntity application,
            TenantContext currentContext) {
        List<AvailableScopesView.EnvironmentScope> environments =
                environmentMapper
                        .selectList(
                                new LambdaQueryWrapper<EnvironmentEntity>()
                                        .eq(EnvironmentEntity::getTenantId, tenantId)
                                        .eq(EnvironmentEntity::getWorkspaceId, workspaceId)
                                        .eq(EnvironmentEntity::getAppId, application.getAppId())
                                        .eq(EnvironmentEntity::getRowStatus, "ACTIVE"))
                        .stream()
                        .filter(
                                environment ->
                                        tenantId.equals(environment.getTenantId())
                                                && workspaceId.equals(environment.getWorkspaceId())
                                                && application
                                                        .getAppId()
                                                        .equals(environment.getAppId())
                                                && "ACTIVE".equals(environment.getRowStatus()))
                        .sorted(
                                Comparator.comparing(
                                        EnvironmentEntity::getEnvironment,
                                        Comparator.nullsLast(String::compareTo)))
                        .map(
                                environment ->
                                        new AvailableScopesView.EnvironmentScope(
                                                environment.getEnvironmentId(),
                                                environment.getEnvironment(),
                                                environment.getStatus(),
                                                currentContext.sameScope(
                                                        tenantId,
                                                        workspaceId,
                                                        application.getAppId(),
                                                        environment.getEnvironmentId())))
                        .toList();
        return new AvailableScopesView.ApplicationScope(
                application.getAppId(),
                application.getAppCode(),
                application.getAppName(),
                application.getStatus(),
                environments);
    }

    private static AvailableScopesView view(
            String userId, TenantContext context, List<AvailableScopesView.TenantScope> tenants) {
        return new AvailableScopesView(
                userId,
                new AvailableScopesView.ScopeSelection(
                        context.getTenantId(),
                        context.getWorkspaceId(),
                        context.getAppId(),
                        context.getEnvironment()),
                tenants);
    }

    private static String displayName(TenantEntity tenant) {
        return tenant.getDisplayName() == null || tenant.getDisplayName().isBlank()
                ? tenant.getTenantName()
                : tenant.getDisplayName();
    }
}
