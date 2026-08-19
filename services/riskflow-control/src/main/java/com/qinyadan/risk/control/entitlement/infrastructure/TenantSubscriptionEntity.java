package com.qinyadan.risk.control.entitlement.infrastructure;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@TableName("tenant_subscription")
public class TenantSubscriptionEntity {
    @TableId(value = "subscription_id", type = IdType.INPUT)
    private String subscriptionId;

    private String tenantId;
    private String subscriptionCode;
    private String planId;
    private String planVersion;
    private String subscriptionStatus;
    private String billingCycle;
    private LocalDateTime startAt;
    private LocalDateTime endAt;
    private LocalDate currentPeriodStart;
    private LocalDate currentPeriodEnd;
    private Boolean autoRenew;
    private LocalDateTime trialStartedAt;
    private LocalDateTime trialEndedAt;
    private String entitlementSnapshotId;
    private String entitlementScopeJson;
    private Long riskScoreQuota;
    private Long decisionQuota;
    private String createdByOperator;
    private String rowStatus;
    private LocalDateTime createdAt;
    private String createdBy;
    private LocalDateTime updatedAt;
    private String updatedBy;
    private Long rowVersion;
    private String requestId;
    private String traceId;
    private String sourceRequestId;
}
