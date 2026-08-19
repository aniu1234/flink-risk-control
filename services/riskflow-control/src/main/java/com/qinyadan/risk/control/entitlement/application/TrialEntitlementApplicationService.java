package com.qinyadan.risk.control.entitlement.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.qinyadan.risk.control.entitlement.api.TrialEntitlementView;
import com.qinyadan.risk.control.entitlement.infrastructure.EntitlementSnapshotEntity;
import com.qinyadan.risk.control.entitlement.infrastructure.EntitlementSnapshotMapper;
import com.qinyadan.risk.control.entitlement.infrastructure.PlanEntity;
import com.qinyadan.risk.control.entitlement.infrastructure.PlanMapper;
import com.qinyadan.risk.control.entitlement.infrastructure.TenantSubscriptionEntity;
import com.qinyadan.risk.control.entitlement.infrastructure.TenantSubscriptionMapper;
import com.qinyadan.risk.platform.id.RiskIds;
import java.time.LocalDateTime;
import java.time.YearMonth;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TrialEntitlementApplicationService {
    private final PlanMapper planMapper;
    private final TenantSubscriptionMapper subscriptionMapper;
    private final EntitlementSnapshotMapper snapshotMapper;
    private final ObjectMapper objectMapper;

    public TrialEntitlementApplicationService(
            PlanMapper planMapper,
            TenantSubscriptionMapper subscriptionMapper,
            EntitlementSnapshotMapper snapshotMapper,
            ObjectMapper objectMapper) {
        this.planMapper = planMapper;
        this.subscriptionMapper = subscriptionMapper;
        this.snapshotMapper = snapshotMapper;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public TrialEntitlementView createTrial(
            String tenantId,
            String planCode,
            String planVersion,
            String operatorId,
            String requestId,
            String traceId) {
        require(tenantId, "tenantId");
        String effectivePlanCode = defaultValue(planCode, "trial");
        String effectivePlanVersion = defaultValue(planVersion, "v1");
        PlanEntity plan =
                planMapper.selectOne(
                        new LambdaQueryWrapper<PlanEntity>()
                                .eq(PlanEntity::getPlanCode, effectivePlanCode)
                                .eq(PlanEntity::getPlanVersion, effectivePlanVersion)
                                .eq(PlanEntity::getStatus, "ACTIVE")
                                .eq(PlanEntity::getRowStatus, "ACTIVE")
                                .last("LIMIT 1"));
        if (plan == null) {
            throw new IllegalArgumentException(
                    "active trial plan not found: "
                            + effectivePlanCode
                            + ":"
                            + effectivePlanVersion);
        }
        TenantSubscriptionEntity existing =
                subscriptionMapper.selectOne(
                        new LambdaQueryWrapper<TenantSubscriptionEntity>()
                                .eq(TenantSubscriptionEntity::getTenantId, tenantId)
                                .eq(TenantSubscriptionEntity::getRowStatus, "ACTIVE")
                                .last("LIMIT 1"));
        if (existing != null)
            throw new IllegalStateException("tenant already has an active subscription");

        LocalDateTime now = LocalDateTime.now();
        int trialDays = plan.getTrialDays() == null ? 14 : plan.getTrialDays();
        LocalDateTime trialEnd = now.plusDays(trialDays);
        String subscriptionId = commercialId("sub");
        String snapshotId = commercialId("ent");
        String snapshotJson = snapshotJson(plan, now, trialEnd);

        TenantSubscriptionEntity subscription = new TenantSubscriptionEntity();
        subscription.setSubscriptionId(subscriptionId);
        subscription.setTenantId(tenantId);
        subscription.setSubscriptionCode("trial-" + tenantId);
        subscription.setPlanId(plan.getPlanId());
        subscription.setPlanVersion(plan.getPlanVersion());
        subscription.setSubscriptionStatus("TRIAL");
        subscription.setBillingCycle("MONTHLY");
        subscription.setStartAt(now);
        subscription.setEndAt(trialEnd);
        subscription.setCurrentPeriodStart(now.toLocalDate());
        subscription.setCurrentPeriodEnd(trialEnd.toLocalDate());
        subscription.setAutoRenew(false);
        subscription.setTrialStartedAt(now);
        subscription.setTrialEndedAt(trialEnd);
        subscription.setEntitlementSnapshotId(snapshotId);
        subscription.setEntitlementScopeJson(snapshotJson);
        subscription.setRiskScoreQuota(plan.getIncludedEvents());
        subscription.setDecisionQuota(plan.getIncludedDecisions());
        subscription.setCreatedByOperator(operatorId);
        subscription.setRowStatus("ACTIVE");
        subscription.setCreatedAt(now);
        subscription.setCreatedBy(operatorId);
        subscription.setUpdatedAt(now);
        subscription.setUpdatedBy(operatorId);
        subscription.setRowVersion(1L);
        subscription.setRequestId(requestId);
        subscription.setTraceId(traceId);
        subscription.setSourceRequestId(requestId);
        if (subscriptionMapper.insert(subscription) != 1) {
            throw new IllegalStateException("trial subscription was not persisted");
        }

        EntitlementSnapshotEntity snapshot = new EntitlementSnapshotEntity();
        snapshot.setSnapshotId(snapshotId);
        snapshot.setTenantId(tenantId);
        snapshot.setSubscriptionId(subscriptionId);
        snapshot.setSnapshotPeriod(YearMonth.from(now).toString());
        snapshot.setSnapshotVersion(1);
        snapshot.setSnapshotJson(snapshotJson);
        snapshot.setEffectiveFrom(now);
        snapshot.setEffectiveTo(trialEnd);
        snapshot.setCreatedReason("TRIAL_ONBOARDING");
        snapshot.setRowStatus("ACTIVE");
        snapshot.setCreatedAt(now);
        snapshot.setCreatedBy(operatorId);
        snapshot.setUpdatedAt(now);
        snapshot.setUpdatedBy(operatorId);
        snapshot.setRowVersion(1L);
        if (snapshotMapper.insert(snapshot) != 1) {
            throw new IllegalStateException("trial entitlement snapshot was not persisted");
        }
        return new TrialEntitlementView(
                subscriptionId,
                snapshotId,
                tenantId,
                plan.getPlanCode(),
                plan.getPlanVersion(),
                "TRIAL",
                plan.getIncludedDecisions(),
                plan.getIncludedEvents(),
                now,
                trialEnd);
    }

    private String snapshotJson(
            PlanEntity plan, LocalDateTime effectiveFrom, LocalDateTime effectiveTo) {
        ObjectNode snapshot = objectMapper.createObjectNode();
        snapshot.put("planCode", plan.getPlanCode());
        snapshot.put("planVersion", plan.getPlanVersion());
        putNullable(snapshot, "decisionQuota", plan.getIncludedDecisions());
        putNullable(snapshot, "eventQuota", plan.getIncludedEvents());
        putNullable(snapshot, "maxQps", plan.getMaxQpsDefault());
        snapshot.put("effectiveFrom", effectiveFrom.toString());
        snapshot.put("effectiveTo", effectiveTo.toString());
        snapshot.set("featureFlags", parseFeatureFlags(plan.getFeatureFlagsJson()));
        try {
            return objectMapper.writeValueAsString(snapshot);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException(
                    "trial entitlement snapshot cannot be serialized", exception);
        }
    }

    private JsonNode parseFeatureFlags(String json) {
        if (json == null || json.isBlank()) return objectMapper.createObjectNode();
        try {
            return objectMapper.readTree(json);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("plan feature flags are not valid JSON", exception);
        }
    }

    private static void putNullable(ObjectNode target, String field, Number value) {
        if (value == null) target.putNull(field);
        else target.put(field, value.longValue());
    }

    private static String commercialId(String prefix) {
        String generated = RiskIds.relationId();
        return prefix + generated.substring(3);
    }

    private static void require(String value, String field) {
        if (value == null || value.isBlank())
            throw new IllegalArgumentException(field + " must not be blank");
    }

    private static String defaultValue(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value.trim();
    }
}
