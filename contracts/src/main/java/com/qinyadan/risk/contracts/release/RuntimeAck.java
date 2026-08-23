package com.qinyadan.risk.contracts.release;

import java.io.Serial;
import java.io.Serializable;

public record RuntimeAck(
        String releaseId,
        String tenantId,
        String workspaceId,
        String appId,
        String environmentId,
        String runtimeType,
        String instanceId,
        String stage,
        String status,
        String runtimeVersion,
        String message)
        implements Serializable {
    @Serial private static final long serialVersionUID = 1L;
}
