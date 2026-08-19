package com.qinyadan.risk.control.release.infrastructure;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

@TableName("runtime_snapshot_content")
public class RuntimeSnapshotContentEntity {
    @TableId(value = "snapshot_id", type = IdType.INPUT)
    private String snapshotId;

    private String contentJson;
    private String contentSha256;
    private LocalDateTime createdAt;
    private String createdBy;
    private Long rowVersion;

    public String getSnapshotId() {
        return snapshotId;
    }

    public void setSnapshotId(String v) {
        snapshotId = v;
    }

    public String getContentJson() {
        return contentJson;
    }

    public void setContentJson(String v) {
        contentJson = v;
    }

    public String getContentSha256() {
        return contentSha256;
    }

    public void setContentSha256(String v) {
        contentSha256 = v;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime v) {
        createdAt = v;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(String v) {
        createdBy = v;
    }

    public Long getRowVersion() {
        return rowVersion;
    }

    public void setRowVersion(Long v) {
        rowVersion = v;
    }
}
