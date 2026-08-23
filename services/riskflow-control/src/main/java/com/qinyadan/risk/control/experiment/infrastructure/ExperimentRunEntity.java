package com.qinyadan.risk.control.experiment.infrastructure;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@TableName("experiment_run")
public class ExperimentRunEntity {
    @TableId(value = "experiment_run_id", type = IdType.INPUT)
    private String experimentRunId;

    private String datasetId;
    private String tenantId;
    private String workspaceId;
    private String appId;
    private String environmentId;
    private String runName;
    private String runMode;
    private String runtimeProfileVersion;
    private String candidateRuleVersionsJson;
    private String status;
    private String sideEffectMode;
    private Long sampleCount;
    private Long processedCount;
    private Long matchedCount;
    private Long errorCount;
    private LocalDateTime startedAt;
    private LocalDateTime finishedAt;
    private String failureCode;
    private String failureMessage;
    private String rowStatus;
    private LocalDateTime createdAt;
    private String createdBy;
    private LocalDateTime updatedAt;
    private String updatedBy;
    private Long rowVersion;
    private String requestId;
    private String traceId;
}
