package com.qinyadan.risk.control.identity.api;

public record CreateMemberRequest(
        String email,
        String memberName,
        String memberType,
        String workspaceId
) {
}
