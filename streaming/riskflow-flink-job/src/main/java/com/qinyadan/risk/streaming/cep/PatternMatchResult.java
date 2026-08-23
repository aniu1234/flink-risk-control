package com.qinyadan.risk.streaming.cep;

import com.qinyadan.risk.contracts.event.Event;
import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;

/** CEP 模式匹配中间结果 CepJob 在模式匹配命中后输出此对象， 携带事件上下文，由下游广播处理函数连接规则引擎后动态解析 action */
public class PatternMatchResult implements Serializable {
    private static final long serialVersionUID = 1L;

    private String userId;
    private String eventId;
    private String eventType;
    private String patternType;
    private String tenantId;
    private String workspaceId;
    private String appId;
    private String environment;
    private String subjectType;
    private String requestId;
    private String traceId;
    private long occurredAt;
    private Map<String, Object> context;
    private Map<String, Object> details;

    public PatternMatchResult() {
        this.context = new HashMap<>();
        this.details = new HashMap<>();
    }

    public PatternMatchResult(String userId, String eventType, String patternType) {
        this();
        this.userId = userId;
        this.eventType = eventType;
        this.patternType = patternType;
    }

    public static PatternMatchResult from(Event event, String patternType) {
        PatternMatchResult result =
                new PatternMatchResult(event.getUserId(), event.getEventType(), patternType);
        result.setTenantId(event.getTenantId());
        result.setWorkspaceId(event.getWorkspaceId());
        result.setAppId(event.getAppId());
        result.setEnvironment(event.getEnvironment());
        result.setSubjectType(event.getSubjectType());
        result.setRequestId(event.getRequestId());
        result.setTraceId(event.getTraceId());
        result.setOccurredAt(event.getTimestamp());
        result.setEventId(event.getEventId());
        return result;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getEventId() {
        return eventId;
    }

    public void setEventId(String eventId) {
        this.eventId = eventId;
    }

    public String getEventType() {
        return eventType;
    }

    public void setEventType(String eventType) {
        this.eventType = eventType;
    }

    public String getPatternType() {
        return patternType;
    }

    public void setPatternType(String patternType) {
        this.patternType = patternType;
    }

    public String getTenantId() {
        return tenantId;
    }

    public void setTenantId(String tenantId) {
        this.tenantId = tenantId;
    }

    public String getWorkspaceId() {
        return workspaceId;
    }

    public void setWorkspaceId(String workspaceId) {
        this.workspaceId = workspaceId;
    }

    public String getAppId() {
        return appId;
    }

    public void setAppId(String appId) {
        this.appId = appId;
    }

    public String getEnvironment() {
        return environment;
    }

    public void setEnvironment(String environment) {
        this.environment = environment;
    }

    public String getSubjectType() {
        return subjectType;
    }

    public void setSubjectType(String subjectType) {
        this.subjectType = subjectType;
    }

    public String getRequestId() {
        return requestId;
    }

    public void setRequestId(String requestId) {
        this.requestId = requestId;
    }

    public String getTraceId() {
        return traceId;
    }

    public void setTraceId(String traceId) {
        this.traceId = traceId;
    }

    public long getOccurredAt() {
        return occurredAt;
    }

    public void setOccurredAt(long occurredAt) {
        this.occurredAt = occurredAt;
    }

    public Map<String, Object> getContext() {
        return context;
    }

    public void setContext(Map<String, Object> context) {
        this.context = context;
    }

    public Map<String, Object> getDetails() {
        return details;
    }

    public void setDetails(Map<String, Object> details) {
        this.details = details;
    }

    @Override
    public String toString() {
        return "PatternMatchResult{"
                + "userId='"
                + userId
                + '\''
                + ", eventType='"
                + eventType
                + '\''
                + ", patternType='"
                + patternType
                + '\''
                + ", context="
                + context
                + '}';
    }
}
