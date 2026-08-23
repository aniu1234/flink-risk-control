package com.qinyadan.risk.control.experiment.infrastructure;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@TableName("evaluation_fact")
public class EvaluationFactEntity {
    @TableId(value = "evaluation_fact_id", type = IdType.INPUT)
    private String evaluationFactId;

    private String experimentRunId;
    private String datasetId;
    private String tenantId;
    private String workspaceId;
    private String appId;
    private String environmentId;
    private String sourceEventId;
    private String ruleVersionId;
    private String ruleId;
    private String evaluationStatus;
    private Boolean matched;
    private String riskLevel;
    private Integer riskScore;
    private String action;
    private Long durationMicros;
    private String inputChecksum;
    private String explanationJson;
    private String sideEffectMode;
    private LocalDateTime evaluatedAt;
    private String rowStatus;
    private LocalDateTime createdAt;
    private String createdBy;
    private String traceId;
}
