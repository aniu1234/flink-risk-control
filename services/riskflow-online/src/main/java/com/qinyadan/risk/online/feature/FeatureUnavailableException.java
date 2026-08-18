package com.qinyadan.risk.online.feature;

public class FeatureUnavailableException extends RuntimeException {
    private final String reasonCode;

    public FeatureUnavailableException(String reasonCode) {
        super(reasonCode);
        this.reasonCode = reasonCode;
    }

    public FeatureUnavailableException(String reasonCode, Throwable cause) {
        super(reasonCode, cause);
        this.reasonCode = reasonCode;
    }

    public String reasonCode() {
        return reasonCode;
    }
}
