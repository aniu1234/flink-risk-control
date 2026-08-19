package com.qinyadan.risk.control.tenant.infrastructure;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("onboarding_progress")
public class OnboardingProgressEntity {
    @TableId
    private String progressId;
    private String tenantId;
    private String taskId;
    private String taskType;
    private String milestoneCode;
    private String milestoneName;
    private String milestoneStatus;
    private String sourceType;
    private String sourceObjectType;
    private String sourceObjectId;
    private String relatedAppId;
    private String relatedEnvironmentId;
    private String ownerUserId;
    private String approverUserId;
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;
    private LocalDateTime dueAt;
    private String blockerReason;
    private BigDecimal progressPercent;
    private Integer retryCount;
    private Integer slaMinutes;
    private Boolean slaBreached;
    @TableField("is_critical_path")
    private Boolean criticalPath;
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
