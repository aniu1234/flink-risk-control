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
@TableName("api_credential_rotation")
public class ApiCredentialRotationEntity {
    @TableId(value = "rotation_id", type = IdType.INPUT)
    private String rotationId;

    private String tenantId;
    private String credentialId;
    private String rotateReason;
    private String secretBeforeRef;
    private String secretAfterRef;
    private String rotationStatus;
    private String performedBy;
    private LocalDateTime rotationAt;
    private LocalDateTime nextRotationPlan;
    private String errorMessage;
    private String rowStatus;
    private LocalDateTime createdAt;
    private String createdBy;
    private LocalDateTime updatedAt;
    private String updatedBy;
    private Long rowVersion;
}
