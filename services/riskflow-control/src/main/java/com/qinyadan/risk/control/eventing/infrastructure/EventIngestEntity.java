package com.qinyadan.risk.control.eventing.infrastructure;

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
@TableName("event_ingest")
public class EventIngestEntity {
    @TableId(value = "event_id", type = IdType.INPUT)
    private String eventId;

    private String tenantId;
    private String workspaceId;
    private String appId;
    private String environmentId;
    private String sourceSystem;
    private String eventType;
    private String subjectType;
    private String subjectIdHash;
    private String subjectFingerprint;
    private LocalDateTime eventTime;
    private LocalDateTime receivedAt;
    private LocalDateTime processedAt;
    private String requestId;
    private String traceId;
    private String correlationId;
    private String eventSchemaCode;
    private String schemaVersion;
    private String payloadRef;
    private String payloadHash;
    private Long payloadSizeBytes;
    private String dedupeKey;
    private Integer idempotentWindowMs;
    private String enrichedSubjectFieldsJson;
    private String validationStatus;
    private String validationErrorsJson;
    private String rowStatus;
    private LocalDateTime createdAt;
    private String createdBy;
    private LocalDateTime updatedAt;
    private String updatedBy;
    private LocalDateTime deletedAt;
    private String deletedBy;
    private Long rowVersion;
}
