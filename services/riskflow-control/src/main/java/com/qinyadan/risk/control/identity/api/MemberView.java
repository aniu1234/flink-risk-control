package com.qinyadan.risk.control.identity.api;

import java.time.LocalDateTime;

public record MemberView(
        String memberId,
        String tenantId,
        String userId,
        String workspaceId,
        String memberName,
        String memberEmail,
        String memberType,
        String status,
        LocalDateTime invitedAt,
        LocalDateTime joinedAt
) {
}
