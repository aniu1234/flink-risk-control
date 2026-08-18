package com.qinyadan.risk.online.runtime;

import lombok.Value;
import java.util.List;

@Value
public class RuntimeSnapshot {
    String tenantId;
    String workspaceId;
    String appId;
    String environment;
    String runtimeProfileVersion;
    List<RuntimeRule> rules;
}
