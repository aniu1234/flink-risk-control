package com.qinyadan.risk.control.identity.api;

public record CreateRoleRequest(
        String roleCode,
        String name,
        String description,
        String scopeType
) {
}
