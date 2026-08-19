package com.qinyadan.risk.control.entitlement.infrastructure;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@TableName("tenant_entitlement")
public class TenantEntitlementEntity {
    @TableId(value = "tenant_entitlement_id", type = IdType.INPUT)
    private String tenantEntitlementId;

    private String tenantId;
    private String entitlementId;
    private String planVersionId;
    private String source;
    private String limitType;
    private String scopeType;
    private String scopeTenantId;
    private String scopeWorkspaceId;
    private String scopeAppId;
    private String scopeEnvironmentId;
    private Boolean toggleValue;
    private BigDecimal softLimit;
    private BigDecimal hardLimit;
    private LocalDateTime effectiveFrom;
    private LocalDateTime effectiveTo;
    private String overrideValueJson;
    private String changeReason;
    private String approvedBy;
    private LocalDateTime approvedAt;
    private String approvedRequestId;
    private String status;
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
