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
@TableName("entitlement_snapshot")
public class EntitlementSnapshotEntity {
    @TableId(value = "snapshot_id", type = IdType.INPUT)
    private String snapshotId;

    private String tenantId;
    private String subscriptionId;
    private String snapshotPeriod;
    private Integer snapshotVersion;
    private String snapshotJson;
    private LocalDateTime effectiveFrom;
    private LocalDateTime effectiveTo;
    private String createdReason;
    private String rowStatus;
    private LocalDateTime createdAt;
    private String createdBy;
    private LocalDateTime updatedAt;
    private String updatedBy;
    private Long rowVersion;
}
