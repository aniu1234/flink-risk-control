package com.qinyadan.risk.control.entitlement.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.qinyadan.risk.control.entitlement.api.QuotaRequests.CreatePlanVersion;
import com.qinyadan.risk.control.entitlement.api.QuotaRequests.UpsertOverride;
import com.qinyadan.risk.control.entitlement.api.QuotaViews.PlanVersionView;
import com.qinyadan.risk.control.entitlement.api.QuotaViews.TenantEntitlementOverrideView;
import com.qinyadan.risk.control.entitlement.api.QuotaViews.TenantQuotaView;
import com.qinyadan.risk.control.entitlement.infrastructure.*;
import com.qinyadan.risk.platform.id.RiskIds;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class QuotaEntitlementApplicationService {
    private static final String DECISION_METRIC = "decision.sync.request";
    private static final Set<String> LIMIT_TYPES =
            Set.of("UNLIMITED", "SOFT", "HARD", "THROTTLE", "OBSERVE");
    private static final Set<String> SCOPE_TYPES =
            Set.of("TENANT", "WORKSPACE", "APP", "ENVIRONMENT");

    private final PlanMapper planMapper;
    private final PlanVersionMapper planVersionMapper;
    private final TenantSubscriptionMapper subscriptionMapper;
    private final EntitlementMapper entitlementMapper;
    private final TenantEntitlementMapper tenantEntitlementMapper;
    private final EntitlementSnapshotMapper snapshotMapper;
    private final ObjectMapper objectMapper;

    public QuotaEntitlementApplicationService(
            PlanMapper planMapper,
            PlanVersionMapper planVersionMapper,
            TenantSubscriptionMapper subscriptionMapper,
            EntitlementMapper entitlementMapper,
            TenantEntitlementMapper tenantEntitlementMapper,
            EntitlementSnapshotMapper snapshotMapper,
            ObjectMapper objectMapper) {
        this.planMapper = planMapper;
        this.planVersionMapper = planVersionMapper;
        this.subscriptionMapper = subscriptionMapper;
        this.entitlementMapper = entitlementMapper;
        this.tenantEntitlementMapper = tenantEntitlementMapper;
        this.snapshotMapper = snapshotMapper;
        this.objectMapper = objectMapper;
    }

    @Transactional(readOnly = true)
    public List<PlanVersionView> listPlans() {
        return planVersionMapper
                .selectList(
                        new LambdaQueryWrapper<PlanVersionEntity>()
                                .eq(PlanVersionEntity::getRowStatus, "ACTIVE")
                                .orderByDesc(PlanVersionEntity::getCreatedAt))
                .stream()
                .map(version -> toPlanView(requirePlan(version.getPlanId()), version))
                .toList();
    }

    @Transactional
    public PlanVersionView createPlanVersion(CreatePlanVersion request, String operatorId) {
        require(request == null ? null : request.planCode(), "planCode");
        require(request.planName(), "planName");
        require(request.planVersion(), "planVersion");
        String limitType = normalize(request.limitType(), "HARD");
        if (!LIMIT_TYPES.contains(limitType))
            throw new IllegalArgumentException("limitType is invalid");
        if (planMapper.selectCount(
                        new LambdaQueryWrapper<PlanEntity>()
                                .eq(PlanEntity::getPlanCode, request.planCode().trim())
                                .eq(PlanEntity::getPlanVersion, request.planVersion().trim())
                                .eq(PlanEntity::getRowStatus, "ACTIVE"))
                > 0) {
            throw new IllegalStateException("plan version already exists");
        }
        LocalDateTime now = LocalDateTime.now();
        PlanEntity plan = new PlanEntity();
        plan.setPlanId(commercialId("pln"));
        plan.setPlanCode(request.planCode().trim());
        plan.setPlanName(request.planName().trim());
        plan.setPlanVersion(request.planVersion().trim());
        plan.setBillingCycle(normalize(request.billingCycle(), "MONTHLY"));
        plan.setBaseFee(request.baseFee() == null ? BigDecimal.ZERO : request.baseFee());
        plan.setCurrency(normalize(request.currency(), "CNY"));
        plan.setTrialDays(request.trialDays());
        plan.setIncludedDecisions(request.includedDecisions());
        plan.setIncludedEvents(request.includedEvents());
        plan.setMaxQpsDefault(request.maxQps() == null ? 100 : request.maxQps());
        plan.setStatus("ACTIVE");
        plan.setFeatureFlagsJson(defaultJson(request.featureFlagsJson()));
        plan.setDescription(request.versionReason());
        plan.setRowStatus("ACTIVE");
        plan.setCreatedAt(now);
        plan.setCreatedBy(operatorId);
        plan.setUpdatedAt(now);
        plan.setUpdatedBy(operatorId);
        plan.setRowVersion(1L);
        if (planMapper.insert(plan) != 1) throw new IllegalStateException("plan was not persisted");

        PlanVersionEntity version = new PlanVersionEntity();
        version.setPlanVersionId(commercialId("plv"));
        version.setPlanId(plan.getPlanId());
        version.setPlanVersion(plan.getPlanVersion());
        version.setVersionName(request.versionName());
        version.setStatus("ACTIVE");
        version.setIsDefault(false);
        version.setEffectiveFrom(request.effectiveFrom() == null ? now : request.effectiveFrom());
        version.setIncludedDecisions(plan.getIncludedDecisions());
        version.setIncludedEvents(plan.getIncludedEvents());
        version.setMaxQps(plan.getMaxQpsDefault());
        version.setMaxApps(request.maxApps());
        version.setMaxEnvironments(request.maxEnvironments());
        version.setMaxWorkspaceCount(request.maxWorkspaces());
        version.setQuotaPolicyJson("{\"decision.sync.request\":\"" + limitType + "\"}");
        version.setFeatureFlagsJson(plan.getFeatureFlagsJson());
        version.setReleaseNotes(request.releaseNotes());
        version.setApprovalStatus("AUTO");
        version.setApprovedAt(now);
        version.setApprovedBy(operatorId);
        version.setVersionReason(request.versionReason());
        version.setRowStatus("ACTIVE");
        version.setCreatedAt(now);
        version.setCreatedBy(operatorId);
        version.setUpdatedAt(now);
        version.setUpdatedBy(operatorId);
        version.setRowVersion(1L);
        if (planVersionMapper.insert(version) != 1)
            throw new IllegalStateException("plan version was not persisted");
        return toPlanView(plan, version);
    }

    @Transactional(readOnly = true)
    public TenantQuotaView resolve(
            String tenantId, String workspaceId, String appId, String environmentId) {
        require(tenantId, "tenantId");
        require(workspaceId, "workspaceId");
        require(appId, "appId");
        require(environmentId, "environmentId");
        TenantSubscriptionEntity subscription = requireSubscription(tenantId);
        PlanEntity plan = requirePlan(subscription.getPlanId());
        EntitlementEntity entitlement =
                entitlementMapper.selectOne(
                        new LambdaQueryWrapper<EntitlementEntity>()
                                .eq(EntitlementEntity::getMetricCode, DECISION_METRIC)
                                .eq(EntitlementEntity::getStatus, "ACTIVE")
                                .eq(EntitlementEntity::getRowStatus, "ACTIVE")
                                .last("LIMIT 1"));
        TenantEntitlementEntity override =
                entitlement == null
                        ? null
                        : tenantEntitlementMapper
                                .selectList(
                                        new LambdaQueryWrapper<TenantEntitlementEntity>()
                                                .eq(TenantEntitlementEntity::getTenantId, tenantId)
                                                .eq(
                                                        TenantEntitlementEntity::getEntitlementId,
                                                        entitlement.getEntitlementId())
                                                .eq(TenantEntitlementEntity::getStatus, "ACTIVE")
                                                .eq(
                                                        TenantEntitlementEntity::getRowStatus,
                                                        "ACTIVE"))
                                .stream()
                                .filter(item -> effective(item, LocalDateTime.now()))
                                .filter(
                                        item ->
                                                scopeRank(
                                                                item,
                                                                tenantId,
                                                                workspaceId,
                                                                appId,
                                                                environmentId)
                                                        >= 0)
                                .max(
                                        Comparator.comparingInt(
                                                item ->
                                                        scopeRank(
                                                                item,
                                                                tenantId,
                                                                workspaceId,
                                                                appId,
                                                                environmentId)))
                                .orElse(null);
        String limitType = override == null ? planLimitType(subscription) : override.getLimitType();
        Long hardLimit =
                override != null && override.getHardLimit() != null
                        ? override.getHardLimit().longValue()
                        : subscription.getDecisionQuota();
        if (hardLimit == null) hardLimit = plan.getIncludedDecisions();
        Long softLimit =
                override != null && override.getSoftLimit() != null
                        ? override.getSoftLimit().longValue()
                        : hardLimit == null ? null : Math.max(1L, hardLimit * 85L / 100L);
        if (Set.of("SUSPENDED", "CANCELLED", "EXPIRED", "CLOSED")
                .contains(subscription.getSubscriptionStatus())) {
            limitType = "HARD";
            hardLimit = 0L;
            softLimit = 0L;
        }
        EntitlementSnapshotEntity snapshot =
                subscription.getEntitlementSnapshotId() == null
                        ? null
                        : snapshotMapper.selectById(subscription.getEntitlementSnapshotId());
        return new TenantQuotaView(
                tenantId,
                workspaceId,
                appId,
                environmentId,
                subscription.getSubscriptionId(),
                subscription.getSubscriptionStatus(),
                plan.getPlanCode(),
                subscription.getPlanVersion(),
                DECISION_METRIC,
                "MONTH",
                limitType,
                softLimit,
                hardLimit,
                plan.getMaxQpsDefault(),
                !Set.of("HARD", "THROTTLE").contains(limitType),
                snapshot == null ? 0 : snapshot.getSnapshotVersion(),
                subscription.getEndAt());
    }

    @Transactional(readOnly = true)
    public TenantQuotaView resolveEvent(
            String tenantId, String workspaceId, String appId, String environmentId) {
        require(tenantId, "tenantId");
        require(workspaceId, "workspaceId");
        require(appId, "appId");
        require(environmentId, "environmentId");
        TenantSubscriptionEntity subscription = requireSubscription(tenantId);
        PlanEntity plan = requirePlan(subscription.getPlanId());
        EntitlementEntity entitlement =
                entitlementMapper.selectOne(
                        new LambdaQueryWrapper<EntitlementEntity>()
                                .eq(EntitlementEntity::getMetricCode, "event.ingested")
                                .eq(EntitlementEntity::getStatus, "ACTIVE")
                                .eq(EntitlementEntity::getRowStatus, "ACTIVE")
                                .last("LIMIT 1"));
        TenantEntitlementEntity override =
                entitlement == null
                        ? null
                        : tenantEntitlementMapper
                                .selectList(
                                        new LambdaQueryWrapper<TenantEntitlementEntity>()
                                                .eq(TenantEntitlementEntity::getTenantId, tenantId)
                                                .eq(
                                                        TenantEntitlementEntity::getEntitlementId,
                                                        entitlement.getEntitlementId())
                                                .eq(TenantEntitlementEntity::getStatus, "ACTIVE")
                                                .eq(
                                                        TenantEntitlementEntity::getRowStatus,
                                                        "ACTIVE"))
                                .stream()
                                .filter(item -> effective(item, LocalDateTime.now()))
                                .filter(
                                        item ->
                                                scopeRank(
                                                                item,
                                                                tenantId,
                                                                workspaceId,
                                                                appId,
                                                                environmentId)
                                                        >= 0)
                                .max(
                                        Comparator.comparingInt(
                                                item ->
                                                        scopeRank(
                                                                item,
                                                                tenantId,
                                                                workspaceId,
                                                                appId,
                                                                environmentId)))
                                .orElse(null);
        String limitType = override == null ? "HARD" : override.getLimitType();
        Long hardLimit =
                override != null && override.getHardLimit() != null
                        ? override.getHardLimit().longValue()
                        : subscription.getRiskScoreQuota();
        if (hardLimit == null) hardLimit = plan.getIncludedEvents();
        Long softLimit =
                override != null && override.getSoftLimit() != null
                        ? override.getSoftLimit().longValue()
                        : hardLimit == null ? null : Math.max(1L, hardLimit * 85L / 100L);
        if (Set.of("SUSPENDED", "CANCELLED", "EXPIRED", "CLOSED")
                .contains(subscription.getSubscriptionStatus())) {
            limitType = "HARD";
            hardLimit = 0L;
            softLimit = 0L;
        }
        EntitlementSnapshotEntity snapshot =
                subscription.getEntitlementSnapshotId() == null
                        ? null
                        : snapshotMapper.selectById(subscription.getEntitlementSnapshotId());
        return new TenantQuotaView(
                tenantId,
                workspaceId,
                appId,
                environmentId,
                subscription.getSubscriptionId(),
                subscription.getSubscriptionStatus(),
                plan.getPlanCode(),
                subscription.getPlanVersion(),
                "event.ingested",
                "MONTH",
                limitType,
                softLimit,
                hardLimit,
                plan.getMaxQpsDefault(),
                !Set.of("HARD", "THROTTLE").contains(limitType),
                snapshot == null ? 0 : snapshot.getSnapshotVersion(),
                subscription.getEndAt());
    }

    @Transactional(readOnly = true)
    public List<TenantEntitlementOverrideView> listOverrides(String tenantId) {
        require(tenantId, "tenantId");
        return tenantEntitlementMapper
                .selectList(
                        new LambdaQueryWrapper<TenantEntitlementEntity>()
                                .eq(TenantEntitlementEntity::getTenantId, tenantId)
                                .eq(TenantEntitlementEntity::getRowStatus, "ACTIVE")
                                .orderByDesc(TenantEntitlementEntity::getCreatedAt))
                .stream()
                .map(this::toOverrideView)
                .toList();
    }

    @Transactional
    public TenantEntitlementOverrideView upsertOverride(
            String tenantId,
            UpsertOverride request,
            String operatorId,
            String requestId,
            String traceId) {
        require(tenantId, "tenantId");
        require(request == null ? null : request.entitlementCode(), "entitlementCode");
        require(request.changeReason(), "changeReason");
        String scopeType = normalize(request.scopeType(), "TENANT");
        String limitType = normalize(request.limitType(), "HARD");
        if (!SCOPE_TYPES.contains(scopeType))
            throw new IllegalArgumentException("scopeType is invalid");
        if (!LIMIT_TYPES.contains(limitType))
            throw new IllegalArgumentException("limitType is invalid");
        validateScope(scopeType, request);
        EntitlementEntity entitlement =
                entitlementMapper.selectOne(
                        new LambdaQueryWrapper<EntitlementEntity>()
                                .eq(
                                        EntitlementEntity::getEntitlementCode,
                                        request.entitlementCode().trim())
                                .eq(EntitlementEntity::getStatus, "ACTIVE")
                                .eq(EntitlementEntity::getRowStatus, "ACTIVE")
                                .last("LIMIT 1"));
        if (entitlement == null)
            throw new IllegalArgumentException("active entitlement was not found");
        LocalDateTime now = LocalDateTime.now();
        tenantEntitlementMapper
                .selectList(
                        new LambdaQueryWrapper<TenantEntitlementEntity>()
                                .eq(TenantEntitlementEntity::getTenantId, tenantId)
                                .eq(
                                        TenantEntitlementEntity::getEntitlementId,
                                        entitlement.getEntitlementId())
                                .eq(TenantEntitlementEntity::getScopeType, scopeType)
                                .eq(TenantEntitlementEntity::getStatus, "ACTIVE"))
                .stream()
                .filter(item -> sameScope(item, request))
                .forEach(
                        item -> {
                            item.setStatus("ARCHIVED");
                            item.setUpdatedAt(now);
                            item.setUpdatedBy(operatorId);
                            item.setRowVersion(item.getRowVersion() + 1L);
                            tenantEntitlementMapper.updateById(item);
                        });
        TenantEntitlementEntity value = new TenantEntitlementEntity();
        value.setTenantEntitlementId(commercialId("teo"));
        value.setTenantId(tenantId);
        value.setEntitlementId(entitlement.getEntitlementId());
        value.setSource("CUSTOM_OVERRIDE");
        value.setLimitType(limitType);
        value.setScopeType(scopeType);
        value.setScopeTenantId(tenantId);
        value.setScopeWorkspaceId(request.workspaceId());
        value.setScopeAppId(request.appId());
        value.setScopeEnvironmentId(request.environmentId());
        value.setToggleValue(request.toggleValue());
        value.setSoftLimit(request.softLimit());
        value.setHardLimit(request.hardLimit());
        value.setEffectiveFrom(request.effectiveFrom() == null ? now : request.effectiveFrom());
        value.setEffectiveTo(request.effectiveTo());
        value.setOverrideValueJson(request.overrideValueJson());
        value.setChangeReason(request.changeReason().trim());
        value.setApprovedBy(operatorId);
        value.setApprovedAt(now);
        value.setApprovedRequestId(requestId);
        value.setStatus("ACTIVE");
        value.setRowStatus("ACTIVE");
        value.setCreatedAt(now);
        value.setCreatedBy(operatorId);
        value.setUpdatedAt(now);
        value.setUpdatedBy(operatorId);
        value.setRowVersion(1L);
        value.setRequestId(requestId);
        value.setTraceId(traceId);
        value.setSourceRequestId(requestId);
        if (tenantEntitlementMapper.insert(value) != 1)
            throw new IllegalStateException("tenant entitlement was not persisted");
        TenantSubscriptionEntity subscription = requireSubscription(tenantId);
        TenantQuotaView resolved =
                resolve(
                        tenantId,
                        defaultValue(request.workspaceId(), tenantId),
                        defaultValue(request.appId(), tenantId),
                        defaultValue(request.environmentId(), "default"));
        writeSnapshot(subscription, resolved, request.changeReason(), operatorId);
        return toOverrideView(value);
    }

    private void writeSnapshot(
            TenantSubscriptionEntity subscription,
            TenantQuotaView quota,
            String reason,
            String operatorId) {
        LocalDateTime now = LocalDateTime.now();
        String period = YearMonth.from(now).toString();
        EntitlementSnapshotEntity latest =
                snapshotMapper.selectOne(
                        new LambdaQueryWrapper<EntitlementSnapshotEntity>()
                                .eq(
                                        EntitlementSnapshotEntity::getTenantId,
                                        subscription.getTenantId())
                                .eq(
                                        EntitlementSnapshotEntity::getSubscriptionId,
                                        subscription.getSubscriptionId())
                                .eq(EntitlementSnapshotEntity::getSnapshotPeriod, period)
                                .orderByDesc(EntitlementSnapshotEntity::getSnapshotVersion)
                                .last("LIMIT 1"));
        EntitlementSnapshotEntity snapshot = new EntitlementSnapshotEntity();
        snapshot.setSnapshotId(commercialId("ens"));
        snapshot.setTenantId(subscription.getTenantId());
        snapshot.setSubscriptionId(subscription.getSubscriptionId());
        snapshot.setSnapshotPeriod(period);
        snapshot.setSnapshotVersion(latest == null ? 1 : latest.getSnapshotVersion() + 1);
        snapshot.setSnapshotJson(writeJson(quota));
        snapshot.setEffectiveFrom(now);
        snapshot.setEffectiveTo(subscription.getEndAt());
        snapshot.setCreatedReason(reason);
        snapshot.setRowStatus("ACTIVE");
        snapshot.setCreatedAt(now);
        snapshot.setCreatedBy(operatorId);
        snapshot.setUpdatedAt(now);
        snapshot.setUpdatedBy(operatorId);
        snapshot.setRowVersion(1L);
        if (snapshotMapper.insert(snapshot) != 1)
            throw new IllegalStateException("entitlement snapshot was not persisted");
        subscription.setEntitlementSnapshotId(snapshot.getSnapshotId());
        subscription.setEntitlementScopeJson(snapshot.getSnapshotJson());
        subscription.setUpdatedAt(now);
        subscription.setUpdatedBy(operatorId);
        subscription.setRowVersion(subscription.getRowVersion() + 1L);
        subscriptionMapper.updateById(subscription);
    }

    private TenantEntitlementOverrideView toOverrideView(TenantEntitlementEntity value) {
        EntitlementEntity entitlement = entitlementMapper.selectById(value.getEntitlementId());
        return new TenantEntitlementOverrideView(
                value.getTenantEntitlementId(),
                value.getTenantId(),
                entitlement == null ? value.getEntitlementId() : entitlement.getEntitlementCode(),
                entitlement == null ? null : entitlement.getMetricCode(),
                value.getScopeType(),
                value.getScopeWorkspaceId(),
                value.getScopeAppId(),
                value.getScopeEnvironmentId(),
                value.getLimitType(),
                value.getSoftLimit(),
                value.getHardLimit(),
                value.getToggleValue(),
                value.getEffectiveFrom(),
                value.getEffectiveTo(),
                value.getChangeReason(),
                value.getStatus(),
                value.getApprovedBy(),
                value.getApprovedAt());
    }

    private PlanVersionView toPlanView(PlanEntity plan, PlanVersionEntity version) {
        String policy =
                version.getQuotaPolicyJson() == null
                        ? "HARD"
                        : version.getQuotaPolicyJson().contains("THROTTLE")
                                ? "THROTTLE"
                                : version.getQuotaPolicyJson().contains("SOFT")
                                        ? "SOFT"
                                        : version.getQuotaPolicyJson().contains("OBSERVE")
                                                ? "OBSERVE"
                                                : "HARD";
        return new PlanVersionView(
                plan.getPlanId(),
                version.getPlanVersionId(),
                plan.getPlanCode(),
                plan.getPlanName(),
                version.getPlanVersion(),
                plan.getBillingCycle(),
                plan.getBaseFee(),
                plan.getCurrency(),
                plan.getTrialDays(),
                version.getIncludedDecisions(),
                version.getIncludedEvents(),
                version.getMaxQps(),
                policy,
                version.getStatus(),
                version.getFeatureFlagsJson(),
                version.getEffectiveFrom());
    }

    private PlanEntity requirePlan(String planId) {
        PlanEntity value = planMapper.selectById(planId);
        if (value == null || !"ACTIVE".equals(value.getRowStatus()))
            throw new IllegalArgumentException("plan was not found");
        return value;
    }

    private TenantSubscriptionEntity requireSubscription(String tenantId) {
        TenantSubscriptionEntity value =
                subscriptionMapper.selectOne(
                        new LambdaQueryWrapper<TenantSubscriptionEntity>()
                                .eq(TenantSubscriptionEntity::getTenantId, tenantId)
                                .eq(TenantSubscriptionEntity::getRowStatus, "ACTIVE")
                                .last("LIMIT 1"));
        if (value == null) throw new IllegalArgumentException("tenant subscription was not found");
        return value;
    }

    private String planLimitType(TenantSubscriptionEntity subscription) {
        PlanVersionEntity version =
                planVersionMapper.selectOne(
                        new LambdaQueryWrapper<PlanVersionEntity>()
                                .eq(PlanVersionEntity::getPlanId, subscription.getPlanId())
                                .eq(
                                        PlanVersionEntity::getPlanVersion,
                                        subscription.getPlanVersion())
                                .eq(PlanVersionEntity::getStatus, "ACTIVE")
                                .eq(PlanVersionEntity::getRowStatus, "ACTIVE")
                                .last("LIMIT 1"));
        if (version == null || version.getQuotaPolicyJson() == null) return "HARD";
        if (version.getQuotaPolicyJson().contains("THROTTLE")) return "THROTTLE";
        if (version.getQuotaPolicyJson().contains("SOFT")) return "SOFT";
        if (version.getQuotaPolicyJson().contains("OBSERVE")) return "OBSERVE";
        return "HARD";
    }

    private static int scopeRank(
            TenantEntitlementEntity item,
            String tenantId,
            String workspaceId,
            String appId,
            String environmentId) {
        if (!tenantId.equals(item.getTenantId())) return -1;
        return switch (item.getScopeType()) {
            case "TENANT" -> 0;
            case "WORKSPACE" -> workspaceId.equals(item.getScopeWorkspaceId()) ? 1 : -1;
            case "APP" ->
                    workspaceId.equals(item.getScopeWorkspaceId())
                                    && appId.equals(item.getScopeAppId())
                            ? 2
                            : -1;
            case "ENVIRONMENT" ->
                    workspaceId.equals(item.getScopeWorkspaceId())
                                    && appId.equals(item.getScopeAppId())
                                    && environmentId.equals(item.getScopeEnvironmentId())
                            ? 3
                            : -1;
            default -> -1;
        };
    }

    private static boolean effective(TenantEntitlementEntity item, LocalDateTime now) {
        return (item.getEffectiveFrom() == null || !item.getEffectiveFrom().isAfter(now))
                && (item.getEffectiveTo() == null || item.getEffectiveTo().isAfter(now));
    }

    private static boolean sameScope(TenantEntitlementEntity item, UpsertOverride request) {
        return equals(item.getScopeWorkspaceId(), request.workspaceId())
                && equals(item.getScopeAppId(), request.appId())
                && equals(item.getScopeEnvironmentId(), request.environmentId());
    }

    private static boolean equals(String left, String right) {
        return left == null ? right == null : left.equals(right);
    }

    private static void validateScope(String scopeType, UpsertOverride request) {
        if ((scopeType.equals("WORKSPACE")
                        || scopeType.equals("APP")
                        || scopeType.equals("ENVIRONMENT"))
                && blank(request.workspaceId()))
            throw new IllegalArgumentException("workspaceId is required for scope");
        if ((scopeType.equals("APP") || scopeType.equals("ENVIRONMENT")) && blank(request.appId()))
            throw new IllegalArgumentException("appId is required for scope");
        if (scopeType.equals("ENVIRONMENT") && blank(request.environmentId()))
            throw new IllegalArgumentException("environmentId is required for scope");
        if (!scopeType.equals("TENANT")
                && request.hardLimit() == null
                && request.toggleValue() == null)
            throw new IllegalArgumentException("an override value is required");
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException failure) {
            throw new IllegalStateException("quota snapshot cannot be serialized", failure);
        }
    }

    private static String commercialId(String prefix) {
        String value = RiskIds.relationId();
        return prefix + value.substring(3);
    }

    private static String normalize(String value, String fallback) {
        return blank(value) ? fallback : value.trim().toUpperCase();
    }

    private static String defaultJson(String value) {
        return blank(value) ? "{}" : value.trim();
    }

    private static String defaultValue(String value, String fallback) {
        return blank(value) ? fallback : value;
    }

    private static boolean blank(String value) {
        return value == null || value.isBlank();
    }

    private static void require(String value, String field) {
        if (blank(value)) throw new IllegalArgumentException(field + " must not be blank");
    }
}
