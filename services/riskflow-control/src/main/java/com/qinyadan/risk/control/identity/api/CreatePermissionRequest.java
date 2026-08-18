package com.qinyadan.risk.control.identity.api;

public record CreatePermissionRequest(
        String permissionCode,
        String resourceDomain,
        String action,
        String effect,
        String description
) {
}
