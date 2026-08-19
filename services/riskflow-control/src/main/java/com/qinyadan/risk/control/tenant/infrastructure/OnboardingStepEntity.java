package com.qinyadan.risk.control.tenant.infrastructure;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@TableName("onboarding_step")
public class OnboardingStepEntity {
    @TableId private String stepId;
    private String tenantId;
    private String taskId;
    private String stepCode;
    private String stepName;
    private String stepStatus;
    private String stepExecutor;
    private String expectedInputJson;
    private String actualOutputJson;
    private LocalDateTime startAt;
    private LocalDateTime doneAt;
    private LocalDateTime dueAt;
    private Integer retryCount;
    private String blockingReason;
    private String rowStatus;
    private LocalDateTime createdAt;
    private String createdBy;
    private LocalDateTime updatedAt;
    private String updatedBy;
    private Long rowVersion;
    private String requestId;
    private String traceId;
}
