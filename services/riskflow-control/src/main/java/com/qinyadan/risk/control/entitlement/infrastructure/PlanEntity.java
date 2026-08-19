package com.qinyadan.risk.control.entitlement.infrastructure;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@TableName("plan")
public class PlanEntity {
    @TableId(value = "plan_id", type = IdType.INPUT)
    private String planId;

    private String planCode;
    private String planName;
    private String planVersion;
    private String billingCycle;
    private BigDecimal baseFee;
    private String currency;
    private Integer trialDays;
    private Long includedDecisions;
    private Long includedEvents;
    private Integer maxQpsDefault;
    private String status;
    private String featureFlagsJson;
    private String description;
    private String rowStatus;
    private LocalDateTime createdAt;
    private String createdBy;
    private LocalDateTime updatedAt;
    private String updatedBy;
    private Long rowVersion;
}
