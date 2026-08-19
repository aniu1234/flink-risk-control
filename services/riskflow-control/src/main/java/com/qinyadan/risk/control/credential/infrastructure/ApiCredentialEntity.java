package com.qinyadan.risk.control.credential.infrastructure;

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
@TableName("api_credential")
public class ApiCredentialEntity {
    @TableId(value = "credential_id", type = IdType.INPUT)
    private String credentialId;

    private String tenantId;
    private String appId;
    private String environmentId;
    private String workspaceId;
    private String credentialName;
    private String keyId;
    private String credentialType;
    private String secretHash;
    private String secretKmsRef;
    private String secretVersion;
    private String allowedSubjectTypesJson;
    private String allowedSubjectKeyHashesJson;
    private Integer rateLimitPerMinute;
    private Integer rateLimitPerHour;
    private String scopeJson;
    private Integer rotateIntervalDays;
    private LocalDateTime lastRotatedAt;
    private LocalDateTime nextRotateAt;
    private LocalDateTime validFrom;
    private LocalDateTime validTo;
    private String ipWhitelistJson;
    private LocalDateTime lastUsedAt;
    private String lastUsedIpHash;
    private LocalDateTime lastErrorAt;
    private String status;
    private LocalDateTime disabledAt;
    private String disabledBy;
    private String disableReason;
    private String rowStatus;
    private LocalDateTime createdAt;
    private String createdBy;
    private LocalDateTime updatedAt;
    private String updatedBy;
    private LocalDateTime deletedAt;
    private String deletedBy;
    private Long rowVersion;
    private String requestId;
    private String traceId;
    private String sourceRequestId;
}
