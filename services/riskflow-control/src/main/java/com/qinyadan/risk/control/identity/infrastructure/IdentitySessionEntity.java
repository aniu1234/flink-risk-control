package com.qinyadan.risk.control.identity.infrastructure;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;

@TableName("identity_session")
@Getter
@Setter
public class IdentitySessionEntity {
    @TableId(value = "identity_session_id", type = IdType.INPUT)
    private String identitySessionId;

    private String userId;
    private String tenantId;
    private String membershipId;
    private String workspaceId;
    private String appId;
    private String environmentId;
    private String sessionTokenJti;
    private String refreshTokenHash;
    private LocalDateTime refreshExpiresAt;
    private String sessionPurpose;
    private String deviceIdHash;
    private String deviceName;
    private String loginIpHash;
    private String uaHash;
    private LocalDateTime issuedAt;
    private LocalDateTime expiresAt;
    private LocalDateTime lastSeenAt;
    private LocalDateTime revokedAt;

    @TableField("is_active")
    private Boolean active;

    private String rowStatus;
    private LocalDateTime createdAt;
    private String createdBy;
    private LocalDateTime updatedAt;
    private String updatedBy;
    private Long rowVersion;
    private String requestId;
    private String traceId;

    public String getIdentitySessionId() {
        return identitySessionId;
    }

    public void setIdentitySessionId(String value) {
        this.identitySessionId = value;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String value) {
        this.userId = value;
    }

    public String getTenantId() {
        return tenantId;
    }

    public void setTenantId(String value) {
        this.tenantId = value;
    }

    public String getMembershipId() {
        return membershipId;
    }

    public void setMembershipId(String value) {
        this.membershipId = value;
    }

    public String getSessionTokenJti() {
        return sessionTokenJti;
    }

    public void setSessionTokenJti(String value) {
        this.sessionTokenJti = value;
    }

    public String getSessionPurpose() {
        return sessionPurpose;
    }

    public void setSessionPurpose(String value) {
        this.sessionPurpose = value;
    }

    public String getDeviceIdHash() {
        return deviceIdHash;
    }

    public void setDeviceIdHash(String value) {
        this.deviceIdHash = value;
    }

    public String getDeviceName() {
        return deviceName;
    }

    public void setDeviceName(String value) {
        this.deviceName = value;
    }

    public String getLoginIpHash() {
        return loginIpHash;
    }

    public void setLoginIpHash(String value) {
        this.loginIpHash = value;
    }

    public String getUaHash() {
        return uaHash;
    }

    public void setUaHash(String value) {
        this.uaHash = value;
    }

    public LocalDateTime getIssuedAt() {
        return issuedAt;
    }

    public void setIssuedAt(LocalDateTime value) {
        this.issuedAt = value;
    }

    public LocalDateTime getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(LocalDateTime value) {
        this.expiresAt = value;
    }

    public LocalDateTime getLastSeenAt() {
        return lastSeenAt;
    }

    public void setLastSeenAt(LocalDateTime value) {
        this.lastSeenAt = value;
    }

    public LocalDateTime getRevokedAt() {
        return revokedAt;
    }

    public void setRevokedAt(LocalDateTime value) {
        this.revokedAt = value;
    }

    public Boolean getActive() {
        return active;
    }

    public void setActive(Boolean value) {
        this.active = value;
    }

    public String getRowStatus() {
        return rowStatus;
    }

    public void setRowStatus(String value) {
        this.rowStatus = value;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime value) {
        this.createdAt = value;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(String value) {
        this.createdBy = value;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime value) {
        this.updatedAt = value;
    }

    public String getUpdatedBy() {
        return updatedBy;
    }

    public void setUpdatedBy(String value) {
        this.updatedBy = value;
    }

    public Long getRowVersion() {
        return rowVersion;
    }

    public void setRowVersion(Long value) {
        this.rowVersion = value;
    }

    public String getRequestId() {
        return requestId;
    }

    public void setRequestId(String value) {
        this.requestId = value;
    }

    public String getTraceId() {
        return traceId;
    }

    public void setTraceId(String value) {
        this.traceId = value;
    }
}
