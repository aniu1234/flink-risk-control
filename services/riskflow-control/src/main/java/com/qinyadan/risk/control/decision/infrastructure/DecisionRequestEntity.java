package com.qinyadan.risk.control.decision.infrastructure;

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
@TableName("decision_request")
public class DecisionRequestEntity {
    @TableId(value = "decision_request_id", type = IdType.INPUT)
    private String decisionRequestId;

    private String tenantId;
    private String appId;
    private String environmentId;
    private String workspaceId;
    private String requestId;
    private String eventId;
    private String requestType;
    private String decisionMode;
    private String subjectType;
    private String subjectIdHash;
    private LocalDateTime receivedAt;
    private Boolean idempotencyCacheHit;
    private String requestStatus;
    private String rowStatus;
    private LocalDateTime createdAt;
    private String createdBy;
    private LocalDateTime updatedAt;
    private String updatedBy;
    private Long rowVersion;
}
