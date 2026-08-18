package com.qinyadan.risk.online.application;

import com.qinyadan.risk.contracts.credential.CredentialScope;

public interface DecisionCredentialResolver {
    CredentialScope resolve(String keyId, String clientSecret);
}
