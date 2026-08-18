package com.qinyadan.risk.control.identity.api;

public record BindMemberRoleRequest(
        String workspaceId,
        String appId,
        String environmentId,
        Boolean defaultRole
) {
}
