package com.qinyadan.risk.online.runtime;

import com.qinyadan.risk.online.quota.domain.QuotaPolicy;
import java.util.List;
import lombok.Value;

@Value
public class RuntimeSnapshot {
    String tenantId;
    String workspaceId;
    String appId;
    String environment;
    String runtimeProfileVersion;
    String failPolicy;
    String staticFailAction;
    int decisionTimeoutMs;
    QuotaPolicy quotaPolicy;
    List<RuntimeRule> rules;
}
