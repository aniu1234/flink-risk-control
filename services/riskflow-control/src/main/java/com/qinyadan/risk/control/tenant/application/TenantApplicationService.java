package com.qinyadan.risk.control.tenant.application;

import com.qinyadan.risk.control.tenant.api.CreateTenantRequest;
import com.qinyadan.risk.control.tenant.api.TenantView;
import com.qinyadan.risk.control.tenant.infrastructure.TenantEntity;
import com.qinyadan.risk.control.tenant.infrastructure.TenantMapper;
import com.qinyadan.risk.platform.id.RiskIds;
import java.time.LocalDateTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TenantApplicationService {
    private static final String DEFAULT_TENANT_TYPE = "ENTERPRISE";
    private static final String DEFAULT_TIER = "BASIC";
    private static final String DEFAULT_ISOLATION = "SHARED";
    private static final String DEFAULT_REGION = "CN";
    private static final String DEFAULT_TIMEZONE = "Asia/Shanghai";

    private final TenantMapper tenantMapper;

    public TenantApplicationService(TenantMapper tenantMapper) {
        this.tenantMapper = tenantMapper;
    }

    @Transactional
    public TenantView create(
            CreateTenantRequest request, String operatorId, String requestId, String traceId) {
        validate(request);

        TenantEntity entity = new TenantEntity();
        entity.setTenantId(RiskIds.tenantId());
        entity.setTenantCode(request.getTenantCode().trim());
        entity.setTenantName(request.getTenantName().trim());
        entity.setDisplayName(defaultValue(request.getDisplayName(), request.getTenantName()));
        entity.setTenantType(defaultValue(request.getTenantType(), DEFAULT_TENANT_TYPE));
        entity.setTenantTier(defaultValue(request.getTenantTier(), DEFAULT_TIER));
        entity.setIsolationLevel(defaultValue(request.getIsolationLevel(), DEFAULT_ISOLATION));
        entity.setStatus("PENDING");
        entity.setIndustry(request.getIndustry());
        entity.setRegion(defaultValue(request.getRegion(), DEFAULT_REGION));
        entity.setTimezone(defaultValue(request.getTimezone(), DEFAULT_TIMEZONE));
        entity.setBillingCurrency("CNY");
        entity.setDefaultLanguage("zh-CN");
        entity.setContactName(request.getContactName());
        entity.setContactEmail(request.getContactEmail());
        entity.setContactPhone(request.getContactPhone());
        entity.setRowStatus("ACTIVE");
        entity.setCreatedAt(LocalDateTime.now());
        entity.setUpdatedAt(entity.getCreatedAt());
        entity.setCreatedBy(operatorId);
        entity.setUpdatedBy(operatorId);
        entity.setRowVersion(1L);
        entity.setRequestId(requestId);
        entity.setTraceId(traceId);
        entity.setSourceRequestId(requestId);

        tenantMapper.insert(entity);
        return toView(entity);
    }

    @Transactional(readOnly = true)
    public TenantView get(String tenantId) {
        TenantEntity entity = tenantMapper.selectById(tenantId);
        if (entity == null || !"ACTIVE".equals(entity.getRowStatus())) {
            throw new IllegalArgumentException("tenant not found: " + tenantId);
        }
        return toView(entity);
    }

    private static void validate(CreateTenantRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("request must not be null");
        }
        require(request.getTenantCode(), "tenantCode");
        if (!request.getTenantCode().matches("[a-z0-9][a-z0-9_-]{2,63}")) {
            throw new IllegalArgumentException(
                    "tenantCode must contain lowercase letters, digits, '_' or '-'");
        }
        require(request.getTenantName(), "tenantName");
    }

    private static void require(String value, String field) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
    }

    private static String defaultValue(String value, String fallback) {
        return value == null || value.trim().isEmpty() ? fallback : value.trim();
    }

    private static TenantView toView(TenantEntity entity) {
        return new TenantView(
                entity.getTenantId(),
                entity.getTenantCode(),
                entity.getTenantName(),
                entity.getDisplayName(),
                entity.getTenantType(),
                entity.getTenantTier(),
                entity.getIsolationLevel(),
                entity.getStatus(),
                entity.getRegion(),
                entity.getTimezone(),
                entity.getContactName(),
                entity.getContactEmail(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }
}
