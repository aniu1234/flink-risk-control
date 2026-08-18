package com.qinyadan.risk.control.identity.api;

public record AcceptInvitationRequest(
        String invitationToken,
        String identityProvider,
        String providerSubject
) {
}
