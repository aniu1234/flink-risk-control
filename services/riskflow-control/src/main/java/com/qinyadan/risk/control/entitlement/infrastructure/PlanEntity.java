package com.qinyadan.risk.control.entitlement.infrastructure;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

@Data
@TableName("plan")
public class PlanEntity {
    @TableId(value = "plan_id", type = IdType.INPUT)
    private String planId;
    private String planCode;
    private String planName;
    private String planVersion;
    private String billingCycle;
    private Integer trialDays;
    private Long includedDecisions;
    private Long includedEvents;
    private Integer maxQpsDefault;
    private String status;
    private String featureFlagsJson;
    private String rowStatus;
}
