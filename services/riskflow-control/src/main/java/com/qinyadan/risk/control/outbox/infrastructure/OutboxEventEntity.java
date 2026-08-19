package com.qinyadan.risk.control.outbox.infrastructure;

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
@TableName("outbox_event")
public class OutboxEventEntity {
    @TableId(value = "outbox_id", type = IdType.INPUT)
    private String outboxId;

    private String tenantId;
    private String appId;
    private String environmentId;
    private String aggregateType;
    private String aggregateId;
    private String eventType;
    private String eventPayloadJson;
    private String eventKey;
    private String topicHint;
    private Integer partitionHint;
    private String status;
    private Integer sendCount;
    private Integer maxSendCount;
    private LocalDateTime nextSendAt;
    private String lastError;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private String createdBy;
    private String updatedBy;
    private Long rowVersion;
    private String requestId;
    private String traceId;
}
