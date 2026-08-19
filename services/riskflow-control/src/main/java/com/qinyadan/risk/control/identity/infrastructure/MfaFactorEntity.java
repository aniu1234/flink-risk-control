package com.qinyadan.risk.control.identity.infrastructure;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@TableName("mfa_factor")
public class MfaFactorEntity {
    @TableId(value = "mfa_factor_id", type = IdType.INPUT)
    private String mfaFactorId;

    private String userId;
    private String factorType;
    private String factorName;
    private String factorSecretRef;
    private String factorStatus;

    @TableField("is_primary")
    private Boolean primary;

    private Integer invalidCount;
    private LocalDateTime verifiedAt;
    private LocalDateTime lastUsedAt;
    private String rowStatus;
    private LocalDateTime createdAt;
    private String createdBy;
    private LocalDateTime updatedAt;
    private String updatedBy;
    private Long rowVersion;
    private String requestId;
    private String traceId;
    private String sourceRequestId;
}
