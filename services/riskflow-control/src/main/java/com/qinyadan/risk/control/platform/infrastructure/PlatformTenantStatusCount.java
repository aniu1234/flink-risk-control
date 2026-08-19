package com.qinyadan.risk.control.platform.infrastructure;

import lombok.Data;

@Data
public class PlatformTenantStatusCount {
    private String status;
    private long total;
}
