package com.qinyadan.risk.control.entitlement.infrastructure;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@TableName("entitlement")
public class EntitlementEntity {
    @TableId(value = "entitlement_id", type = IdType.INPUT)
    private String entitlementId;

    private String entitlementCode;
    private String entitlementName;
    private String entitlementType;
    private String metricCode;
    private String unit;
    private String valueType;
    private String applyScope;
    private String status;
    private String rowStatus;
}
