package com.qinyadan.risk.control.identity.application;

public record SessionClientMetadata(String deviceIdHash, String deviceName,
                                    String loginIpHash, String userAgentHash) {
    public static SessionClientMetadata unknown() {
        return new SessionClientMetadata(null, "Unknown device", null, null);
    }
}
