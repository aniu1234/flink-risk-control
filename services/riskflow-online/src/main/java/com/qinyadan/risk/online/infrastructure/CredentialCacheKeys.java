package com.qinyadan.risk.online.infrastructure;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

final class CredentialCacheKeys {
    private static final String PREFIX = "riskflow:online:credential:v1:";

    private CredentialCacheKeys() {}

    static String scope(String keyId, String clientSecret) {
        return PREFIX + sha256(keyId + ":" + clientSecret);
    }

    static String lock(String keyId, String clientSecret) {
        return scope(keyId, clientSecret) + ":lock";
    }

    private static String sha256(String value) {
        try {
            byte[] digest =
                    MessageDigest.getInstance("SHA-256")
                            .digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder result = new StringBuilder(digest.length * 2);
            for (byte item : digest) result.append(String.format("%02x", item));
            return result.toString();
        } catch (NoSuchAlgorithmException unavailable) {
            throw new IllegalStateException("SHA-256 is unavailable", unavailable);
        }
    }
}
