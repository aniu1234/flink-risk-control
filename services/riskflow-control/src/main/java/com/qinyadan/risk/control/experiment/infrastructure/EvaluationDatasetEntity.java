package com.qinyadan.risk.control.experiment.infrastructure;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@TableName("evaluation_dataset")
public class EvaluationDatasetEntity {
    @TableId(value = "dataset_id", type = IdType.INPUT)
    private String datasetId;

    private String tenantId;
    private String workspaceId;
    private String appId;
    private String environmentId;
    private String datasetName;
    private String eventType;
    private String sourceType;
    private String filterJson;
    private Long sampleCount;
    private LocalDateTime eventTimeFrom;
    private LocalDateTime eventTimeTo;
    private String featureSnapshotVersion;
    private LocalDateTime labelCutoffAt;
    private String contentUri;
    private String contentSha256;
    private String status;
    private String sideEffectMode;
    private String rowStatus;
    private LocalDateTime createdAt;
    private String createdBy;
    private LocalDateTime updatedAt;
    private String updatedBy;
    private Long rowVersion;
    private String requestId;
    private String traceId;
}
