package com.qinyadan.risk.control.identity.application;

public class StepUpRequiredException extends RuntimeException {
    private final String action;

    public StepUpRequiredException(String action, String message) {
        super(message);
        this.action = action;
    }

    public String getAction() {
        return action;
    }
}
