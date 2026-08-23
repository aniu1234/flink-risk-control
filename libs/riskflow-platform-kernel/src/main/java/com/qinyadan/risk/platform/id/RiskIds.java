package com.qinyadan.risk.platform.id;

import java.nio.ByteBuffer;
import java.util.Base64;
import java.util.UUID;

/** Stable ID factory. The prefix makes IDs searchable across logs and events. */
public final class RiskIds {
    private RiskIds() {}

    public static String requestId() {
        return prefixed("req");
    }

    public static String decisionId() {
        return prefixed("dec");
    }

    public static String decisionRequestId() {
        return prefixed("drq");
    }

    public static String eventId() {
        return prefixed("evt");
    }

    public static String releaseId() {
        return prefixed("rel");
    }

    public static String tenantId() {
        return prefixed("ten");
    }

    public static String workspaceId() {
        return prefixed("wsp");
    }

    public static String appId() {
        return prefixed("app");
    }

    public static String environmentId() {
        return prefixed("env");
    }

    public static String userId() {
        return prefixed("usr");
    }

    public static String memberId() {
        return prefixed("mem");
    }

    public static String roleId() {
        return prefixed("rol");
    }

    public static String permissionId() {
        return prefixed("prm");
    }

    public static String relationId() {
        return prefixed("rel");
    }

    public static String memberRoleId() {
        return prefixed("mrl");
    }

    public static String identitySessionId() {
        return prefixed("ses");
    }

    public static String tokenJti() {
        return prefixed("jti");
    }

    public static String ruleSetId() {
        return prefixed("rset");
    }

    public static String ruleDefinitionId() {
        return prefixed("rdef");
    }

    public static String ruleVersionId() {
        return prefixed("rver");
    }

    public static String snapshotId() {
        return prefixed("snap");
    }

    public static String releaseAckId() {
        return prefixed("rack");
    }

    public static String outboxId() {
        return prefixed("obx");
    }

    public static String onboardingTaskId() {
        return prefixed("onb");
    }

    public static String onboardingProgressId() {
        return prefixed("opg");
    }

    public static String onboardingStepId() {
        return prefixed("ost");
    }

    public static String resourceRouteId() {
        return prefixed("rrt");
    }

    public static String runtimeProfileId() {
        return prefixed("rpf");
    }

    public static String riskCaseId() {
        return prefixed("cas");
    }

    public static String riskCaseTransitionId() {
        return prefixed("ctr");
    }

    public static String riskCaseDecisionLinkId() {
        return prefixed("cdl");
    }

    public static String manualFeedbackId() {
        return prefixed("fdb");
    }

    public static String decisionDispositionId() {
        return prefixed("dsp");
    }

    public static String riskOperationTagId() {
        return prefixed("tag");
    }

    public static String inboxId() {
        return prefixed("ibx");
    }

    public static String usageEventId() {
        return prefixed("use");
    }

    public static String evaluationDatasetId() {
        return prefixed("eds");
    }

    public static String experimentRunId() {
        return prefixed("xrun");
    }

    public static String evaluationFactId() {
        return prefixed("evf");
    }

    private static String prefixed(String prefix) {
        UUID uuid = UUID.randomUUID();
        byte[] bytes =
                ByteBuffer.allocate(16)
                        .putLong(uuid.getMostSignificantBits())
                        .putLong(uuid.getLeastSignificantBits())
                        .array();
        return prefix + "_" + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
