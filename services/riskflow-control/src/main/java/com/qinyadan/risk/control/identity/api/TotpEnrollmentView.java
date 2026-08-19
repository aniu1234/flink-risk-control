package com.qinyadan.risk.control.identity.api;

import java.util.List;

public record TotpEnrollmentView(String factorId, String secret, String otpAuthUri,
                                 List<String> recoveryCodes) { }
