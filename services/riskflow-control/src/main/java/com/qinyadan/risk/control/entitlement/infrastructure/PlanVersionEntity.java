package com.qinyadan.risk.control.entitlement.infrastructure;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@TableName("plan_version")
public class PlanVersionEntity {
    @TableId(value = "plan_version_id", type = IdType.INPUT)
    private String planVersionId;

    private String planId;
    private String planVersion;
    private String versionName;
    private String status;
    private Boolean isDefault;
    private LocalDateTime effectiveFrom;
    private LocalDateTime effectiveTo;
    private String planScopeJson;
    private Long includedDecisions;
    private Long includedEvents;
    private Integer maxQps;
    private Integer maxApps;
    private Integer maxEnvironments;
    private Integer maxWorkspaceCount;
    private String quotaPolicyJson;
    private String featureFlagsJson;
    private String releaseNotes;
    private String approvalStatus;
    private LocalDateTime approvedAt;
    private String approvedBy;
    private String rollbackPlan;
    private String versionReason;
    private String rowStatus;
    private LocalDateTime createdAt;
    private String createdBy;
    private LocalDateTime updatedAt;
    private String updatedBy;
    private Long rowVersion;
}
