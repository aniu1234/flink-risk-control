package com.qinyadan.risk.control.tenant.infrastructure;

import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@TableName("tenant_lifecycle_resource_snapshot")
public class TenantLifecycleResourceSnapshotEntity {
    private String taskId;
    private String tenantId;
    private String resourceType;
    private String resourceId;
    private String previousStatus;
    private Boolean previousFlag;
    private LocalDateTime restoredAt;
    private String rowStatus;
    private LocalDateTime createdAt;
    private String createdBy;
    private LocalDateTime updatedAt;
    private String updatedBy;
    private Long rowVersion;
    private String requestId;
    private String traceId;
}
