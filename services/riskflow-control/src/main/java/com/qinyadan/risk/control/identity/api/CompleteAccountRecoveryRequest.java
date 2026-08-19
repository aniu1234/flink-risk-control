package com.qinyadan.risk.control.identity.api;

public record CompleteAccountRecoveryRequest(String identifier, String recoveryCode) { }
