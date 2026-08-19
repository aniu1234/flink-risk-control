package com.qinyadan.risk.control.audit.infrastructure;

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
@TableName("audit_log")
public class AuditLogEntity {
    @TableId(value = "audit_id", type = IdType.INPUT)
    private String auditId;

    private String tenantId;
    private String workspaceId;
    private String appId;
    private String environmentId;
    private String actorUserId;
    private String actorMembershipId;
    private String actorType;
    private String supportSessionId;
    private String resourceType;
    private String resourceId;
    private String operation;
    private String requestMethod;
    private String requestUri;
    private Integer httpStatus;
    private String result;
    private String resultCode;
    private String resultMessage;
    private String beforeSnapshotHash;
    private String afterSnapshotHash;
    private String changeFieldsJson;
    private String resourceScopeJson;
    private String ipHash;
    private String uaHash;
    private String requestId;
    private String traceId;
    private LocalDateTime createdAt;
    private Long rowVersion;
}
