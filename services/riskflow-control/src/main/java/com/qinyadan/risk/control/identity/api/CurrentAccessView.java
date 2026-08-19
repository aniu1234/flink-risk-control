package com.qinyadan.risk.control.identity.api;

import java.util.List;

public record CurrentAccessView(
        String userId,
        String scopeKey,
        List<String> allowedPermissions,
        List<String> deniedPermissions,
        List<MenuItem> menus) {
    public record MenuItem(
            String key,
            String path,
            String label,
            String icon,
            int order,
            String requiredPermission) {}
}
