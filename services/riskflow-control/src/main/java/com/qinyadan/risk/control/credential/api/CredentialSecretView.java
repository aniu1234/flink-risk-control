package com.qinyadan.risk.control.credential.api;

public record CredentialSecretView(
        CredentialView credential, String clientSecret, boolean displayOnce) {}
