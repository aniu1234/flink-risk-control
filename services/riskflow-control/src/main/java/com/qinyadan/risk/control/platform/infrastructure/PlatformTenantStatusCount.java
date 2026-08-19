package com.qinyadan.risk.control.platform.infrastructure;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class PlatformTenantStatusCount {
    private String status;
    private long total;
}
