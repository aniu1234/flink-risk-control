package com.qinyadan.risk.control.identity.api;

public record InvitationView(
        String invitationToken,
        String memberId,
        String tenantId,
        String email,
        long expiresInSeconds
) {
}
