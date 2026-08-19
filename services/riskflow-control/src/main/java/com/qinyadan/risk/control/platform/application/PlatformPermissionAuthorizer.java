package com.qinyadan.risk.control.platform.application;

import com.qinyadan.risk.control.platform.infrastructure.PlatformPermissionMapper;
import com.qinyadan.risk.platform.context.TenantContext;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class PlatformPermissionAuthorizer {
    private final PlatformPermissionMapper permissionMapper;

    public boolean isAllowed(TenantContext context, String permissionCode) {
        if (context == null || permissionCode == null || permissionCode.isBlank()) return false;
        List<String> effects =
                permissionMapper.findEffects(context.getSubjectId(), permissionCode.trim());
        if (effects.stream().anyMatch("DENY"::equals)) return false;
        return effects.stream().anyMatch("ALLOW"::equals);
    }
}
