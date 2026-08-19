package com.qinyadan.risk.control.platform.api;

import java.util.List;
import java.util.Map;

public record PlatformTenantPageView(
        List<PlatformTenantView> items,
        long total,
        int page,
        int pageSize,
        Map<String, Long> statusCounts
) { }
