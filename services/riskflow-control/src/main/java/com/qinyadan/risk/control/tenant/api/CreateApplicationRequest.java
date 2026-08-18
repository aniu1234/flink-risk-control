package com.qinyadan.risk.control.tenant.api;

public record CreateApplicationRequest(
        String appCode,
        String appName,
        String appType,
        String timezone,
        String defaultSubjectType,
        String industry,
        Boolean sandbox,
        Boolean demo,
        String serviceOwnerUserId,
        String securityOwnerUserId,
        String contactEmail,
        String contactPhone,
        Integer dataRetentionDays
) {
}
