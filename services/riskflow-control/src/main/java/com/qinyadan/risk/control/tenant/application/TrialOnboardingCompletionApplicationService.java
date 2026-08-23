package com.qinyadan.risk.control.tenant.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.qinyadan.risk.control.credential.api.CreateCredentialRequest;
import com.qinyadan.risk.control.credential.api.CredentialSecretView;
import com.qinyadan.risk.control.credential.application.CredentialApplicationService;
import com.qinyadan.risk.control.credential.domain.CredentialScopeCatalog;
import com.qinyadan.risk.control.entitlement.api.TrialEntitlementView;
import com.qinyadan.risk.control.entitlement.application.TrialEntitlementApplicationService;
import com.qinyadan.risk.control.identity.api.BindMemberRoleRequest;
import com.qinyadan.risk.control.identity.api.CreateMemberRequest;
import com.qinyadan.risk.control.identity.api.CreatePermissionRequest;
import com.qinyadan.risk.control.identity.api.CreateRoleRequest;
import com.qinyadan.risk.control.identity.api.MemberView;
import com.qinyadan.risk.control.identity.api.PermissionView;
import com.qinyadan.risk.control.identity.api.RoleView;
import com.qinyadan.risk.control.identity.application.RbacApplicationService;
import com.qinyadan.risk.control.identity.application.RbacBindingApplicationService;
import com.qinyadan.risk.control.identity.application.TenantMemberApplicationService;
import com.qinyadan.risk.control.tenant.api.CompleteTrialOnboardingRequest;
import com.qinyadan.risk.control.tenant.api.CompleteTrialOnboardingView;
import com.qinyadan.risk.control.tenant.infrastructure.OnboardingTaskEntity;
import com.qinyadan.risk.control.tenant.infrastructure.OnboardingTaskMapper;
import com.qinyadan.risk.control.tenant.infrastructure.TenantEntity;
import com.qinyadan.risk.control.tenant.infrastructure.TenantMapper;
import com.qinyadan.risk.platform.context.TenantContext;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TrialOnboardingCompletionApplicationService {
    private static final List<String> DEFAULT_SCOPES =
            List.of(CredentialScopeCatalog.DECISION_EVALUATE, CredentialScopeCatalog.EVENT_INGEST);
    private static final List<DefaultPermission> OWNER_PERMISSIONS =
            List.of(
                    new DefaultPermission(
                            "billing.subscription.read",
                            "billing.subscription",
                            "read",
                            "Read subscription, usage and effective quotas"),
                    new DefaultPermission(
                            "identity.member.read",
                            "identity.member",
                            "read",
                            "Read tenant members"),
                    new DefaultPermission(
                            "identity.member.write",
                            "identity.member",
                            "write",
                            "Create and update tenant members"),
                    new DefaultPermission(
                            "identity.member.activate",
                            "identity.member",
                            "activate",
                            "Activate tenant members"),
                    new DefaultPermission(
                            "identity.member.invite",
                            "identity.member",
                            "invite",
                            "Invite tenant members"),
                    new DefaultPermission(
                            "identity.role.read", "identity.role", "read", "Read tenant roles"),
                    new DefaultPermission(
                            "identity.role.write",
                            "identity.role",
                            "write",
                            "Create and update tenant roles"),
                    new DefaultPermission(
                            "identity.role.assign",
                            "identity.role",
                            "assign",
                            "Assign tenant roles to members"),
                    new DefaultPermission(
                            "identity.permission.write",
                            "identity.permission",
                            "write",
                            "Create tenant permissions"),
                    new DefaultPermission(
                            "identity.session.revoke",
                            "identity.session",
                            "revoke",
                            "Revoke tenant sessions"),
                    new DefaultPermission(
                            "release.rollback",
                            "release",
                            "rollback",
                            "Roll back a runtime release to its stable source snapshot"));

    private final OnboardingTaskMapper onboardingTaskMapper;
    private final TenantMapper tenantMapper;
    private final WorkspaceApplicationService workspaceService;
    private final ApplicationApplicationService applicationService;
    private final EnvironmentApplicationService environmentService;
    private final TenantMemberApplicationService memberService;
    private final RbacApplicationService rbacService;
    private final RbacBindingApplicationService rbacBindingService;
    private final TrialEntitlementApplicationService entitlementService;
    private final CredentialApplicationService credentialService;

    public TrialOnboardingCompletionApplicationService(
            OnboardingTaskMapper onboardingTaskMapper,
            TenantMapper tenantMapper,
            WorkspaceApplicationService workspaceService,
            ApplicationApplicationService applicationService,
            EnvironmentApplicationService environmentService,
            TenantMemberApplicationService memberService,
            RbacApplicationService rbacService,
            RbacBindingApplicationService rbacBindingService,
            TrialEntitlementApplicationService entitlementService,
            CredentialApplicationService credentialService) {
        this.onboardingTaskMapper = onboardingTaskMapper;
        this.tenantMapper = tenantMapper;
        this.workspaceService = workspaceService;
        this.applicationService = applicationService;
        this.environmentService = environmentService;
        this.memberService = memberService;
        this.rbacService = rbacService;
        this.rbacBindingService = rbacBindingService;
        this.entitlementService = entitlementService;
        this.credentialService = credentialService;
    }

    @Transactional
    public CompleteTrialOnboardingView complete(
            String taskId,
            CompleteTrialOnboardingRequest request,
            String operatorId,
            String requestId,
            String traceId) {
        validate(taskId, request, requestId);
        String effectiveOperator = defaultValue(operatorId, "system");
        String effectiveTraceId = defaultValue(traceId, requestId);
        OnboardingTaskEntity task =
                onboardingTaskMapper.selectOne(
                        new LambdaQueryWrapper<OnboardingTaskEntity>()
                                .eq(OnboardingTaskEntity::getTaskId, taskId)
                                .eq(OnboardingTaskEntity::getRowStatus, "ACTIVE")
                                .last("LIMIT 1"));
        if (task == null)
            throw new IllegalArgumentException("trial onboarding task not found: " + taskId);
        if (!"TRIAL_SETUP".equals(task.getTaskType())) {
            throw new IllegalStateException("onboarding task is not a trial setup task");
        }
        if (!"IN_PROGRESS".equals(task.getStatus())) {
            throw new IllegalStateException(
                    "trial onboarding task cannot complete from status: " + task.getStatus());
        }
        if (!request.appId().equals(task.getRelatedAppId())) {
            throw new IllegalArgumentException("appId does not match onboarding task scope");
        }

        String tenantId = task.getTenantId();
        workspaceService.get(tenantId, request.workspaceId());
        applicationService.get(tenantId, request.workspaceId(), request.appId());
        environmentService.get(
                tenantId, request.workspaceId(), request.appId(), request.environmentId());

        MemberView administrator =
                memberService.create(
                        tenantId,
                        new CreateMemberRequest(
                                request.adminEmail(),
                                request.adminName(),
                                "HUMAN",
                                request.workspaceId()),
                        effectiveOperator,
                        requestId,
                        effectiveTraceId);
        administrator =
                memberService.activate(
                        tenantId,
                        administrator.memberId(),
                        effectiveOperator,
                        requestId,
                        effectiveTraceId);
        RoleView ownerRole =
                rbacService.createRole(
                        tenantId,
                        new CreateRoleRequest(
                                "OWNER",
                                "Tenant Owner",
                                "Built-in owner role created by trial onboarding",
                                "TENANT"),
                        effectiveOperator,
                        requestId,
                        effectiveTraceId);
        for (DefaultPermission definition : OWNER_PERMISSIONS) {
            PermissionView permission =
                    rbacService.createPermission(
                            tenantId,
                            new CreatePermissionRequest(
                                    definition.code(),
                                    definition.domain(),
                                    definition.action(),
                                    "ALLOW",
                                    definition.description()),
                            effectiveOperator,
                            requestId,
                            effectiveTraceId);
            rbacBindingService.bindPermission(
                    tenantId,
                    ownerRole.roleId(),
                    permission.permissionId(),
                    effectiveOperator,
                    requestId,
                    effectiveTraceId);
        }
        rbacBindingService.bindMemberRole(
                tenantId,
                administrator.memberId(),
                ownerRole.roleId(),
                new BindMemberRoleRequest(
                        request.workspaceId(), request.appId(), request.environmentId(), true),
                effectiveOperator,
                requestId,
                effectiveTraceId);

        TrialEntitlementView entitlement =
                entitlementService.createTrial(
                        tenantId,
                        request.planCode(),
                        request.planVersion(),
                        effectiveOperator,
                        requestId,
                        effectiveTraceId);
        TenantContext adminContext =
                TenantContext.fromTrustedClaims(
                        tenantId,
                        request.workspaceId(),
                        request.appId(),
                        request.environmentId(),
                        administrator.userId());
        CredentialSecretView credential =
                credentialService.create(
                        adminContext,
                        tenantId,
                        request.workspaceId(),
                        request.appId(),
                        request.environmentId(),
                        new CreateCredentialRequest(
                                defaultValue(request.credentialName(), "trial-default"),
                                "API_KEY",
                                normalizeScopes(request.credentialScopes()),
                                6000,
                                100000,
                                90,
                                entitlement.effectiveTo(),
                                "TRIAL_ONBOARDING"),
                        requestId,
                        effectiveTraceId);

        activateTenant(tenantId, effectiveOperator, requestId, effectiveTraceId);
        completeTask(task, administrator.userId(), effectiveOperator, requestId, effectiveTraceId);
        return new CompleteTrialOnboardingView(
                taskId,
                "DONE",
                tenantId,
                "TRIAL",
                administrator,
                ownerRole,
                entitlement,
                credential);
    }

    private void activateTenant(
            String tenantId, String operatorId, String requestId, String traceId) {
        TenantEntity tenant = tenantMapper.selectById(tenantId);
        if (tenant == null || !"ACTIVE".equals(tenant.getRowStatus())) {
            throw new IllegalArgumentException("tenant not found: " + tenantId);
        }
        if (!"PENDING".equals(tenant.getStatus())) {
            throw new IllegalStateException(
                    "tenant cannot enter trial from status: " + tenant.getStatus());
        }
        LocalDateTime now = LocalDateTime.now();
        long version = tenant.getRowVersion() == null ? 1L : tenant.getRowVersion();
        int updated =
                tenantMapper.update(
                        null,
                        new LambdaUpdateWrapper<TenantEntity>()
                                .eq(TenantEntity::getTenantId, tenantId)
                                .eq(TenantEntity::getStatus, "PENDING")
                                .eq(TenantEntity::getRowVersion, version)
                                .set(TenantEntity::getStatus, "TRIAL")
                                .set(TenantEntity::getUpdatedAt, now)
                                .set(TenantEntity::getUpdatedBy, operatorId)
                                .set(TenantEntity::getRowVersion, version + 1)
                                .set(TenantEntity::getRequestId, requestId)
                                .set(TenantEntity::getTraceId, traceId));
        if (updated != 1) throw new IllegalStateException("tenant status changed concurrently");
    }

    private void completeTask(
            OnboardingTaskEntity task,
            String ownerUserId,
            String operatorId,
            String requestId,
            String traceId) {
        long version = task.getRowVersion() == null ? 1L : task.getRowVersion();
        int updated =
                onboardingTaskMapper.update(
                        null,
                        new LambdaUpdateWrapper<OnboardingTaskEntity>()
                                .eq(OnboardingTaskEntity::getTaskId, task.getTaskId())
                                .eq(OnboardingTaskEntity::getStatus, "IN_PROGRESS")
                                .eq(OnboardingTaskEntity::getRowVersion, version)
                                .set(OnboardingTaskEntity::getStatus, "DONE")
                                .set(OnboardingTaskEntity::getOwnerUserId, ownerUserId)
                                .set(OnboardingTaskEntity::getCurrentStepCode, "TRIAL_READY")
                                .set(
                                        OnboardingTaskEntity::getCompletionPercent,
                                        new BigDecimal("100.00"))
                                .set(OnboardingTaskEntity::getUpdatedAt, LocalDateTime.now())
                                .set(OnboardingTaskEntity::getUpdatedBy, operatorId)
                                .set(OnboardingTaskEntity::getRowVersion, version + 1)
                                .set(OnboardingTaskEntity::getRequestId, requestId)
                                .set(OnboardingTaskEntity::getTraceId, traceId));
        if (updated != 1) throw new IllegalStateException("onboarding task changed concurrently");
    }

    private static void validate(
            String taskId, CompleteTrialOnboardingRequest request, String requestId) {
        require(taskId, "taskId");
        require(requestId, "X-Request-Id");
        if (request == null) throw new IllegalArgumentException("request body must not be null");
        require(request.workspaceId(), "workspaceId");
        require(request.appId(), "appId");
        require(request.environmentId(), "environmentId");
        require(request.adminEmail(), "adminEmail");
        if (!request.adminEmail().contains("@"))
            throw new IllegalArgumentException("adminEmail is invalid");
    }

    private static List<String> normalizeScopes(List<String> scopes) {
        return CredentialScopeCatalog.requireAllowed(
                scopes == null || scopes.isEmpty() ? DEFAULT_SCOPES : scopes);
    }

    private static void require(String value, String field) {
        if (value == null || value.isBlank())
            throw new IllegalArgumentException(field + " must not be blank");
    }

    private static String defaultValue(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value.trim();
    }

    private record DefaultPermission(
            String code, String domain, String action, String description) {}
}
