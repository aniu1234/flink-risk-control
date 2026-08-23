package com.qinyadan.risk.control.strategy.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.qinyadan.risk.control.strategy.api.CreateRuleRequest;
import com.qinyadan.risk.control.strategy.api.CreateRuleSetRequest;
import com.qinyadan.risk.control.strategy.api.CreateRuleVersionRequest;
import com.qinyadan.risk.control.strategy.api.StrategyViews.RuleSetView;
import com.qinyadan.risk.control.strategy.api.StrategyViews.RuleVersionView;
import com.qinyadan.risk.control.strategy.api.StrategyViews.RuleView;
import com.qinyadan.risk.control.strategy.infrastructure.RuleDefinitionEntity;
import com.qinyadan.risk.control.strategy.infrastructure.RuleDefinitionMapper;
import com.qinyadan.risk.control.strategy.infrastructure.RuleSetEntity;
import com.qinyadan.risk.control.strategy.infrastructure.RuleSetMapper;
import com.qinyadan.risk.control.strategy.infrastructure.RuleVersionEntity;
import com.qinyadan.risk.control.strategy.infrastructure.RuleVersionMapper;
import com.qinyadan.risk.control.tenant.application.ApplicationApplicationService;
import com.qinyadan.risk.control.tenant.application.EnvironmentApplicationService;
import com.qinyadan.risk.control.tenant.application.WorkspaceApplicationService;
import com.qinyadan.risk.kernel.compiler.AviatorRuleCompiler;
import com.qinyadan.risk.platform.id.RiskIds;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class StrategyApplicationService {
    private final RuleSetMapper ruleSetMapper;
    private final RuleDefinitionMapper ruleDefinitionMapper;
    private final RuleVersionMapper ruleVersionMapper;
    private final WorkspaceApplicationService workspaceApplicationService;
    private final ApplicationApplicationService applicationApplicationService;
    private final EnvironmentApplicationService environmentApplicationService;
    private final AviatorRuleCompiler ruleCompiler = new AviatorRuleCompiler();

    public StrategyApplicationService(
            RuleSetMapper ruleSetMapper,
            RuleDefinitionMapper ruleDefinitionMapper,
            RuleVersionMapper ruleVersionMapper,
            WorkspaceApplicationService workspaceApplicationService,
            ApplicationApplicationService applicationApplicationService,
            EnvironmentApplicationService environmentApplicationService) {
        this.ruleSetMapper = ruleSetMapper;
        this.ruleDefinitionMapper = ruleDefinitionMapper;
        this.ruleVersionMapper = ruleVersionMapper;
        this.workspaceApplicationService = workspaceApplicationService;
        this.applicationApplicationService = applicationApplicationService;
        this.environmentApplicationService = environmentApplicationService;
    }

    @Transactional
    public RuleSetView createRuleSet(
            String tenantId,
            String workspaceId,
            String appId,
            String environmentId,
            CreateRuleSetRequest request,
            String operatorId,
            String requestId,
            String traceId) {
        validateScope(tenantId, workspaceId, appId, environmentId);
        require(request == null ? null : request.ruleSetCode(), "ruleSetCode");
        require(request == null ? null : request.ruleSetName(), "ruleSetName");
        String scenario = defaultValue(request.scenario(), "CUSTOM");
        String purpose = defaultValue(request.purpose(), "RISK_SCORE");
        if (!scenario.matches("LOGIN|OFFER|ORDER|ACTIVITY|CUSTOM")) {
            throw new IllegalArgumentException("scenario is invalid");
        }
        if (!purpose.matches("BLOCK|VERIFY|RISK_SCORE")) {
            throw new IllegalArgumentException("purpose is invalid");
        }
        if (ruleSetMapper.selectOne(
                        new LambdaQueryWrapper<RuleSetEntity>()
                                .eq(RuleSetEntity::getTenantId, tenantId)
                                .eq(RuleSetEntity::getWorkspaceId, workspaceId)
                                .eq(RuleSetEntity::getAppId, appId)
                                .eq(RuleSetEntity::getEnvironmentId, environmentId)
                                .eq(RuleSetEntity::getRuleSetCode, request.ruleSetCode().trim())
                                .eq(RuleSetEntity::getRowStatus, "ACTIVE")
                                .last("LIMIT 1"))
                != null) {
            throw new IllegalArgumentException("ruleSetCode already exists in scope");
        }

        RuleSetEntity entity = new RuleSetEntity();
        entity.setRuleSetId(RiskIds.ruleSetId());
        entity.setTenantId(tenantId);
        entity.setWorkspaceId(workspaceId);
        entity.setAppId(appId);
        entity.setEnvironmentId(environmentId);
        entity.setRuleSetCode(request.ruleSetCode().trim());
        entity.setRuleSetName(request.ruleSetName().trim());
        entity.setScenario(scenario);
        entity.setPurpose(purpose);
        entity.setStatus("DRAFT");
        entity.setDefaultSet(false);
        entity.setActiveVersionNo(0L);
        entity.setDraftVersionNo(0L);
        entity.setTagsJson(request.tagsJson());
        fillAudit(entity, operatorId, requestId, traceId);
        ruleSetMapper.insert(entity);
        return toView(entity);
    }

    @Transactional
    public RuleView createRule(
            String tenantId,
            String workspaceId,
            String appId,
            String environmentId,
            String ruleSetId,
            CreateRuleRequest request,
            String operatorId,
            String requestId,
            String traceId) {
        RuleSetEntity set = requireRuleSet(tenantId, workspaceId, appId, environmentId, ruleSetId);
        require(request == null ? null : request.ruleCode(), "ruleCode");
        require(request == null ? null : request.ruleName(), "ruleName");
        require(request == null ? null : request.ruleType(), "ruleType");
        RuleDefinitionEntity entity = new RuleDefinitionEntity();
        entity.setRuleId(RiskIds.ruleDefinitionId());
        entity.setRuleSetId(set.getRuleSetId());
        entity.setTenantId(tenantId);
        entity.setWorkspaceId(workspaceId);
        entity.setAppId(appId);
        entity.setEnvironmentId(environmentId);
        entity.setRuleCode(request.ruleCode().trim());
        entity.setRuleName(request.ruleName().trim());
        entity.setRuleCategory(defaultValue(request.ruleCategory(), "STANDARD"));
        String ruleType = request.ruleType().trim().toUpperCase();
        if (!Set.of("EXPRESSION", "THRESHOLD", "CEP", "LIST", "MODEL").contains(ruleType)) {
            throw new IllegalArgumentException("ruleType is invalid");
        }
        entity.setRuleType(ruleType);
        String action = defaultValue(request.actionRecommendation(), "REVIEW").toUpperCase();
        if (!Set.of("ALLOW", "WARN", "VERIFY", "REVIEW", "LIMIT", "DISABLE", "BLOCK")
                .contains(action)) {
            throw new IllegalArgumentException("actionRecommendation is invalid");
        }
        entity.setActionRecommendation(action);
        String riskLevel =
                defaultValue(request.riskLevel(), riskLevelForAction(action)).toUpperCase();
        if (!Set.of("LOW", "MEDIUM", "HIGH", "CRITICAL").contains(riskLevel)) {
            throw new IllegalArgumentException("riskLevel is invalid");
        }
        entity.setRiskLevel(riskLevel);
        entity.setPriority(bounded(request.priority(), 100, 1, 10_000, "priority"));
        entity.setRiskScoreWeight(
                bounded(request.riskScoreWeight(), 100, 1, 100, "riskScoreWeight"));
        entity.setStatus("DRAFT");
        entity.setCurrentVersionNo(0L);
        entity.setActiveVersionNo(0L);
        entity.setDescription(request.description());
        entity.setRationale(request.rationale());
        entity.setRowStatus("ACTIVE");
        fillAudit(entity, operatorId, requestId, traceId);
        ruleDefinitionMapper.insert(entity);
        set.setDraftVersionNo(
                Math.max(set.getDraftVersionNo() == null ? 0L : set.getDraftVersionNo(), 0L));
        ruleSetMapper.updateById(set);
        return toView(entity);
    }

    @Transactional
    public RuleVersionView createVersion(
            String tenantId,
            String workspaceId,
            String appId,
            String environmentId,
            String ruleSetId,
            String ruleId,
            CreateRuleVersionRequest request,
            String operatorId,
            String requestId,
            String traceId) {
        requireRuleSet(tenantId, workspaceId, appId, environmentId, ruleSetId);
        RuleDefinitionEntity rule =
                requireRule(tenantId, workspaceId, appId, environmentId, ruleSetId, ruleId);
        require(request == null ? null : request.dslText(), "dslText");
        String language = defaultValue(request.dslLanguage(), "AVIATOR").toUpperCase();
        if (!"AVIATOR".equals(language))
            throw new IllegalArgumentException("only AVIATOR is supported by current compiler");
        RuleVersionEntity latest =
                ruleVersionMapper.selectOne(
                        new LambdaQueryWrapper<RuleVersionEntity>()
                                .eq(RuleVersionEntity::getTenantId, tenantId)
                                .eq(RuleVersionEntity::getWorkspaceId, workspaceId)
                                .eq(RuleVersionEntity::getAppId, appId)
                                .eq(RuleVersionEntity::getEnvironmentId, environmentId)
                                .eq(RuleVersionEntity::getRuleId, ruleId)
                                .eq(RuleVersionEntity::getRowStatus, "ACTIVE")
                                .orderByDesc(RuleVersionEntity::getVersionNo)
                                .last("LIMIT 1"));
        long versionNo = latest == null ? 1L : latest.getVersionNo() + 1L;
        RuleVersionEntity version = new RuleVersionEntity();
        version.setRuleVersionId(RiskIds.ruleVersionId());
        version.setRuleId(ruleId);
        version.setTenantId(tenantId);
        version.setWorkspaceId(workspaceId);
        version.setAppId(appId);
        version.setEnvironmentId(environmentId);
        version.setVersionNo(versionNo);
        version.setSourceVersionId(request.sourceVersionId());
        version.setDslLanguage(language);
        version.setDslText(request.dslText().trim());
        version.setActionJson(request.actionJson());
        version.setFeatureRefsJson(request.featureRefsJson());
        version.setInputValidationSchema(request.inputValidationSchema());
        version.setPublishForApprovalReason(request.publishForApprovalReason());
        version.setStatus("DRAFT");
        version.setRowStatus("ACTIVE");
        fillAudit(version, operatorId, requestId, traceId);
        ruleVersionMapper.insert(version);
        rule.setCurrentVersionNo(versionNo);
        rule.setUpdatedAt(LocalDateTime.now());
        rule.setUpdatedBy(operatorId);
        rule.setRowVersion(rule.getRowVersion() == null ? 1L : rule.getRowVersion() + 1L);
        ruleDefinitionMapper.updateById(rule);
        return toView(version);
    }

    @Transactional
    public RuleVersionView validateVersion(
            String tenantId,
            String workspaceId,
            String appId,
            String environmentId,
            String ruleSetId,
            String ruleId,
            long versionNo,
            String operatorId,
            String requestId,
            String traceId) {
        requireRuleSet(tenantId, workspaceId, appId, environmentId, ruleSetId);
        RuleDefinitionEntity rule =
                requireRule(tenantId, workspaceId, appId, environmentId, ruleSetId, ruleId);
        RuleVersionEntity version =
                ruleVersionMapper.selectOne(
                        new LambdaQueryWrapper<RuleVersionEntity>()
                                .eq(RuleVersionEntity::getTenantId, tenantId)
                                .eq(RuleVersionEntity::getWorkspaceId, workspaceId)
                                .eq(RuleVersionEntity::getAppId, appId)
                                .eq(RuleVersionEntity::getEnvironmentId, environmentId)
                                .eq(RuleVersionEntity::getRuleId, ruleId)
                                .eq(RuleVersionEntity::getVersionNo, versionNo)
                                .eq(RuleVersionEntity::getRowStatus, "ACTIVE")
                                .last("LIMIT 1"));
        if (version == null) throw new IllegalArgumentException("rule version not found");
        ruleCompiler.compile(ruleId + ":" + versionNo, version.getDslText());
        String checksum = sha256(version.getDslLanguage() + "\n" + version.getDslText());
        version.setCompiledChecksum(checksum);
        version.setCompiledIrJson("{\"compiler\":\"aviator\",\"checksum\":\"" + checksum + "\"}");
        version.setCompiledRuntimeVersion("riskflow-decision-kernel");
        version.setStatus("APPROVED");
        version.setApprovedBy(operatorId);
        version.setApprovedAt(LocalDateTime.now());
        version.setUpdatedAt(LocalDateTime.now());
        version.setUpdatedBy(operatorId);
        version.setRowVersion(version.getRowVersion() == null ? 1L : version.getRowVersion() + 1L);
        version.setRequestId(defaultValue(requestId, version.getRequestId()));
        version.setTraceId(defaultValue(traceId, version.getTraceId()));
        ruleVersionMapper.updateById(version);
        rule.setStatus("ACTIVE");
        rule.setUpdatedAt(LocalDateTime.now());
        rule.setUpdatedBy(operatorId);
        ruleDefinitionMapper.updateById(rule);
        return toView(version);
    }

    @Transactional(readOnly = true)
    public List<RuleSetView> listRuleSets(
            String tenantId, String workspaceId, String appId, String environmentId) {
        validateScope(tenantId, workspaceId, appId, environmentId);
        return ruleSetMapper
                .selectList(
                        new LambdaQueryWrapper<RuleSetEntity>()
                                .eq(RuleSetEntity::getTenantId, tenantId)
                                .eq(RuleSetEntity::getWorkspaceId, workspaceId)
                                .eq(RuleSetEntity::getAppId, appId)
                                .eq(RuleSetEntity::getEnvironmentId, environmentId)
                                .eq(RuleSetEntity::getRowStatus, "ACTIVE")
                                .orderByDesc(RuleSetEntity::getCreatedAt))
                .stream()
                .map(StrategyApplicationService::toView)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<RuleView> listRules(
            String tenantId,
            String workspaceId,
            String appId,
            String environmentId,
            String ruleSetId) {
        requireRuleSet(tenantId, workspaceId, appId, environmentId, ruleSetId);
        return ruleDefinitionMapper
                .selectList(
                        new LambdaQueryWrapper<RuleDefinitionEntity>()
                                .eq(RuleDefinitionEntity::getTenantId, tenantId)
                                .eq(RuleDefinitionEntity::getWorkspaceId, workspaceId)
                                .eq(RuleDefinitionEntity::getAppId, appId)
                                .eq(RuleDefinitionEntity::getEnvironmentId, environmentId)
                                .eq(RuleDefinitionEntity::getRuleSetId, ruleSetId)
                                .eq(RuleDefinitionEntity::getRowStatus, "ACTIVE")
                                .orderByAsc(RuleDefinitionEntity::getPriority)
                                .orderByDesc(RuleDefinitionEntity::getCreatedAt))
                .stream()
                .map(StrategyApplicationService::toView)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<RuleVersionView> listVersions(
            String tenantId,
            String workspaceId,
            String appId,
            String environmentId,
            String ruleSetId,
            String ruleId) {
        requireRuleSet(tenantId, workspaceId, appId, environmentId, ruleSetId);
        requireRule(tenantId, workspaceId, appId, environmentId, ruleSetId, ruleId);
        return ruleVersionMapper
                .selectList(
                        new LambdaQueryWrapper<RuleVersionEntity>()
                                .eq(RuleVersionEntity::getTenantId, tenantId)
                                .eq(RuleVersionEntity::getWorkspaceId, workspaceId)
                                .eq(RuleVersionEntity::getAppId, appId)
                                .eq(RuleVersionEntity::getEnvironmentId, environmentId)
                                .eq(RuleVersionEntity::getRuleId, ruleId)
                                .eq(RuleVersionEntity::getRowStatus, "ACTIVE")
                                .orderByDesc(RuleVersionEntity::getVersionNo))
                .stream()
                .map(StrategyApplicationService::toView)
                .toList();
    }

    @Transactional(readOnly = true)
    public RuleSetView getRuleSet(
            String tenantId,
            String workspaceId,
            String appId,
            String environmentId,
            String ruleSetId) {
        return toView(requireRuleSet(tenantId, workspaceId, appId, environmentId, ruleSetId));
    }

    private void validateScope(
            String tenantId, String workspaceId, String appId, String environmentId) {
        workspaceApplicationService.get(tenantId, workspaceId);
        applicationApplicationService.get(tenantId, workspaceId, appId);
        environmentApplicationService.get(tenantId, workspaceId, appId, environmentId);
    }

    private RuleSetEntity requireRuleSet(
            String tenantId,
            String workspaceId,
            String appId,
            String environmentId,
            String ruleSetId) {
        validateScope(tenantId, workspaceId, appId, environmentId);
        RuleSetEntity entity =
                ruleSetMapper.selectOne(
                        new LambdaQueryWrapper<RuleSetEntity>()
                                .eq(RuleSetEntity::getTenantId, tenantId)
                                .eq(RuleSetEntity::getWorkspaceId, workspaceId)
                                .eq(RuleSetEntity::getAppId, appId)
                                .eq(RuleSetEntity::getEnvironmentId, environmentId)
                                .eq(RuleSetEntity::getRuleSetId, ruleSetId)
                                .eq(RuleSetEntity::getRowStatus, "ACTIVE")
                                .last("LIMIT 1"));
        if (entity == null)
            throw new IllegalArgumentException("rule set not found in scope: " + ruleSetId);
        return entity;
    }

    private RuleDefinitionEntity requireRule(
            String tenantId,
            String workspaceId,
            String appId,
            String environmentId,
            String ruleSetId,
            String ruleId) {
        RuleDefinitionEntity entity =
                ruleDefinitionMapper.selectOne(
                        new LambdaQueryWrapper<RuleDefinitionEntity>()
                                .eq(RuleDefinitionEntity::getTenantId, tenantId)
                                .eq(RuleDefinitionEntity::getWorkspaceId, workspaceId)
                                .eq(RuleDefinitionEntity::getAppId, appId)
                                .eq(RuleDefinitionEntity::getEnvironmentId, environmentId)
                                .eq(RuleDefinitionEntity::getRuleSetId, ruleSetId)
                                .eq(RuleDefinitionEntity::getRuleId, ruleId)
                                .eq(RuleDefinitionEntity::getRowStatus, "ACTIVE")
                                .last("LIMIT 1"));
        if (entity == null)
            throw new IllegalArgumentException("rule not found in scope: " + ruleId);
        return entity;
    }

    private static void require(String value, String field) {
        if (value == null || value.isBlank())
            throw new IllegalArgumentException(field + " must not be blank");
    }

    private static String defaultValue(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value.trim();
    }

    private static int bounded(
            Integer value, int fallback, int minimum, int maximum, String field) {
        int resolved = value == null ? fallback : value;
        if (resolved < minimum || resolved > maximum) {
            throw new IllegalArgumentException(
                    field + " must be between " + minimum + " and " + maximum);
        }
        return resolved;
    }

    private static String riskLevelForAction(String action) {
        return switch (action) {
            case "ALLOW" -> "LOW";
            case "WARN" -> "MEDIUM";
            case "VERIFY", "REVIEW", "LIMIT" -> "HIGH";
            case "DISABLE", "BLOCK" -> "CRITICAL";
            default -> throw new IllegalArgumentException("actionRecommendation is invalid");
        };
    }

    private static void fillAudit(
            Object entity, String operatorId, String requestId, String traceId) {
        LocalDateTime now = LocalDateTime.now();
        if (entity instanceof RuleSetEntity value) {
            value.setCreatedAt(now);
            value.setUpdatedAt(now);
            value.setCreatedBy(operatorId);
            value.setUpdatedBy(operatorId);
            value.setRowVersion(1L);
            value.setRowStatus("ACTIVE");
            value.setRequestId(requestId);
            value.setTraceId(traceId);
        } else if (entity instanceof RuleDefinitionEntity value) {
            value.setCreatedAt(now);
            value.setUpdatedAt(now);
            value.setCreatedBy(operatorId);
            value.setUpdatedBy(operatorId);
            value.setRowVersion(1L);
            value.setRequestId(requestId);
            value.setTraceId(traceId);
        } else if (entity instanceof RuleVersionEntity value) {
            value.setCreatedAt(now);
            value.setUpdatedAt(now);
            value.setCreatedBy(operatorId);
            value.setUpdatedBy(operatorId);
            value.setRowVersion(1L);
            value.setRequestId(requestId);
            value.setTraceId(traceId);
        }
    }

    private static String sha256(String value) {
        try {
            byte[] digest =
                    MessageDigest.getInstance("SHA-256")
                            .digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder result = new StringBuilder();
            for (byte item : digest) result.append(String.format("%02x", item));
            return result.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is unavailable", e);
        }
    }

    private static RuleSetView toView(RuleSetEntity value) {
        return new RuleSetView(
                value.getRuleSetId(),
                value.getTenantId(),
                value.getWorkspaceId(),
                value.getAppId(),
                value.getEnvironmentId(),
                value.getRuleSetCode(),
                value.getRuleSetName(),
                value.getScenario(),
                value.getPurpose(),
                value.getStatus(),
                value.getActiveVersionNo(),
                value.getDraftVersionNo(),
                value.getCreatedAt());
    }

    private static RuleView toView(RuleDefinitionEntity value) {
        return new RuleView(
                value.getRuleId(),
                value.getRuleSetId(),
                value.getTenantId(),
                value.getWorkspaceId(),
                value.getAppId(),
                value.getEnvironmentId(),
                value.getRuleCode(),
                value.getRuleName(),
                value.getRuleCategory(),
                value.getRuleType(),
                value.getRiskLevel(),
                value.getActionRecommendation(),
                value.getPriority(),
                value.getRiskScoreWeight(),
                value.getStatus(),
                value.getCurrentVersionNo(),
                value.getActiveVersionNo(),
                value.getCreatedAt());
    }

    private static RuleVersionView toView(RuleVersionEntity value) {
        return new RuleVersionView(
                value.getRuleVersionId(),
                value.getRuleId(),
                value.getTenantId(),
                value.getWorkspaceId(),
                value.getAppId(),
                value.getEnvironmentId(),
                value.getVersionNo(),
                value.getDslLanguage(),
                value.getDslText(),
                value.getCompiledChecksum(),
                value.getStatus(),
                value.getApprovedBy(),
                value.getApprovedAt(),
                value.getCreatedAt());
    }
}
