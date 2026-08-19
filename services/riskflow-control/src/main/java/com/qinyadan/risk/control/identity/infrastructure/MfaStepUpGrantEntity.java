package com.qinyadan.risk.control.identity.infrastructure;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("mfa_step_up_grant")
public class MfaStepUpGrantEntity {
    @TableId(value = "grant_id", type = IdType.INPUT)
    private String grantId;
    private String tenantId;
    private String userId;
    private String identitySessionId;
    private String actionCode;
    private String tokenHash;
    private LocalDateTime expiresAt;
    private LocalDateTime consumedAt;
    private String rowStatus;
    private LocalDateTime createdAt;
    private String createdBy;
    private LocalDateTime updatedAt;
    private String updatedBy;
    private Long rowVersion;
    private String requestId;
    private String traceId;
}
