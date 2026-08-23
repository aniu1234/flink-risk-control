package com.qinyadan.risk.control.riskops.application;

import com.qinyadan.risk.control.riskops.api.RiskOperationRequests.*;
import com.qinyadan.risk.control.riskops.api.RiskOperationViews;
import com.qinyadan.risk.control.riskops.domain.RiskCaseStatusMachine;
import com.qinyadan.risk.control.riskops.domain.RiskOperationModels.*;
import com.qinyadan.risk.control.riskops.infrastructure.RiskOperationRepository;
import java.time.LocalDateTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RiskOperationApplicationService {
    private final RiskOperationRepository repository;

    public RiskOperationApplicationService(RiskOperationRepository repository) {
        this.repository = repository;
    }

    public RiskOperationViews.DecisionPage listDecisions(
            Scope scope,
            String riskLevel,
            String finalAction,
            String decisionStatus,
            String subjectIdHash,
            LocalDateTime from,
            LocalDateTime to,
            Integer page,
            Integer pageSize) {
        int safePage = page == null ? 1 : Math.max(1, page);
        int safeSize = pageSize == null ? 20 : Math.max(1, Math.min(100, pageSize));
        DecisionPage result =
                repository.listDecisions(
                        scope,
                        riskLevel,
                        finalAction,
                        decisionStatus,
                        subjectIdHash,
                        from,
                        to,
                        safePage,
                        safeSize);
        return new RiskOperationViews.DecisionPage(
                result.items().stream().map(RiskOperationViews.Decision::from).toList(),
                result.total(),
                result.page(),
                result.pageSize());
    }

    public RiskOperationViews.DecisionDetail decisionDetail(Scope scope, String decisionId) {
        Decision decision = repository.requireDecision(scope, required(decisionId, "decisionId"));
        return new RiskOperationViews.DecisionDetail(
                RiskOperationViews.Decision.from(decision),
                repository.ruleHits(scope, decisionId).stream()
                        .map(RiskOperationViews.RuleHit::from)
                        .toList(),
                repository.dispositions(scope, decisionId).stream()
                        .map(RiskOperationViews.Disposition::from)
                        .toList(),
                repository.feedback(scope, decisionId, null).stream()
                        .map(RiskOperationViews.Feedback::from)
                        .toList(),
                repository.tags(scope, "DECISION", decisionId).stream()
                        .map(RiskOperationViews.Tag::from)
                        .toList(),
                repository.decisionCases(scope, decisionId).stream()
                        .map(RiskOperationViews.RiskCase::from)
                        .toList());
    }

    public RiskOperationViews.CasePage listCases(
            Scope scope,
            String status,
            String priority,
            String assignedTo,
            Integer page,
            Integer pageSize) {
        int safePage = page == null ? 1 : Math.max(1, page);
        int safeSize = pageSize == null ? 20 : Math.max(1, Math.min(100, pageSize));
        CasePage result =
                repository.listCases(scope, status, priority, assignedTo, safePage, safeSize);
        return new RiskOperationViews.CasePage(
                result.items().stream().map(RiskOperationViews.RiskCase::from).toList(),
                result.total(),
                result.page(),
                result.pageSize());
    }

    public RiskOperationViews.CaseDetail caseDetail(Scope scope, String caseId) {
        RiskCase riskCase = repository.requireCase(scope, required(caseId, "caseId"));
        return new RiskOperationViews.CaseDetail(
                RiskOperationViews.RiskCase.from(riskCase),
                repository.caseDecisionIds(scope, caseId),
                repository.transitions(scope, caseId).stream()
                        .map(RiskOperationViews.CaseTransition::from)
                        .toList(),
                repository.feedback(scope, null, caseId).stream()
                        .map(RiskOperationViews.Feedback::from)
                        .toList(),
                repository.tags(scope, "CASE", caseId).stream()
                        .map(RiskOperationViews.Tag::from)
                        .toList());
    }

    @Transactional
    public RiskOperationViews.RiskCase createCase(
            Scope scope,
            String decisionId,
            CreateCase request,
            String operatorId,
            String requestId,
            String traceId) {
        requireWrite(operatorId, requestId);
        if (request == null) throw new IllegalArgumentException("request is required");
        Decision decision = repository.requireDecision(scope, required(decisionId, "decisionId"));
        return RiskOperationViews.RiskCase.from(
                repository.createCase(
                        scope,
                        decision,
                        enumValue(
                                request.caseType(),
                                "FRAUD",
                                "FRAUD",
                                "ABUSE",
                                "ACCOUNT_TAKEOVER",
                                "MODEL_GAP",
                                "FALSE_POSITIVE"),
                        enumValue(
                                request.priority(),
                                decision.riskLevel(),
                                "LOW",
                                "MEDIUM",
                                "HIGH",
                                "CRITICAL"),
                        request.assignedTo(),
                        request.ownerTeam(),
                        request.dueAt(),
                        request.reason(),
                        operatorId,
                        requestId,
                        traceId));
    }

    @Transactional
    public RiskOperationViews.RiskCase transitionCase(
            Scope scope,
            String caseId,
            TransitionCase request,
            String operatorId,
            String requestId,
            String traceId) {
        requireWrite(operatorId, requestId);
        if (request == null) throw new IllegalArgumentException("request is required");
        RiskCase riskCase = repository.requireCase(scope, required(caseId, "caseId"));
        String toStatus =
                enumValue(
                        request.toStatus(),
                        null,
                        "OPEN",
                        "ASSIGNED",
                        "IN_REVIEW",
                        "SUSPENDED",
                        "CLOSED");
        RiskCaseStatusMachine.requireTransition(
                riskCase.status(),
                toStatus,
                request.assignedTo(),
                request.finalDecision(),
                request.reason());
        return RiskOperationViews.RiskCase.from(
                repository.transitionCase(
                        scope,
                        riskCase,
                        toStatus,
                        request.reason(),
                        request.assignedTo(),
                        request.finalDecision(),
                        request.nextDueAt(),
                        request.evidenceJson(),
                        operatorId,
                        requestId,
                        traceId));
    }

    @Transactional
    public RiskOperationViews.Feedback createFeedback(
            Scope scope,
            String decisionId,
            CreateFeedback request,
            String operatorId,
            String requestId,
            String traceId) {
        requireWrite(operatorId, requestId);
        if (request == null) throw new IllegalArgumentException("request is required");
        Decision decision = repository.requireDecision(scope, required(decisionId, "decisionId"));
        String feedbackType =
                enumValue(
                        request.feedbackType(),
                        null,
                        "TRUE_POSITIVE",
                        "FALSE_POSITIVE",
                        "NEEDS_REVIEW",
                        "ESCALATE");
        if (request.confidence() != null
                && (request.confidence().signum() < 0
                        || request.confidence().compareTo(new java.math.BigDecimal("100")) > 0)) {
            throw new IllegalArgumentException("confidence must be between 0 and 100");
        }
        return RiskOperationViews.Feedback.from(
                repository.createFeedback(
                        scope,
                        decision,
                        null,
                        feedbackType,
                        request.label(),
                        request.confidence(),
                        enumValue(
                                request.labelSource(),
                                "BACKOFFICE",
                                "BACKOFFICE",
                                "SUPPORT",
                                "AUDIT"),
                        request.evidenceJson(),
                        operatorId,
                        requestId,
                        traceId));
    }

    @Transactional
    public RiskOperationViews.Disposition createDisposition(
            Scope scope,
            String decisionId,
            CreateDisposition request,
            String operatorId,
            String requestId,
            String traceId) {
        requireWrite(operatorId, requestId);
        if (request == null) throw new IllegalArgumentException("request is required");
        Decision decision = repository.requireDecision(scope, required(decisionId, "decisionId"));
        return RiskOperationViews.Disposition.from(
                repository.createDisposition(
                        scope,
                        decision,
                        required(request.idempotencyId(), "idempotencyId"),
                        request.sourceSystem(),
                        enumValue(
                                request.executedAction(),
                                null,
                                "APPROVED",
                                "REJECTED",
                                "REVIEWED",
                                "TIMEOUT",
                                "ERROR"),
                        enumValue(request.executionStatus(), null, "SUCCESS", "FAILED", "PARTIAL"),
                        request.businessResult(),
                        request.resultAmount(),
                        request.businessOrderId(),
                        request.merchantReference(),
                        request.executedAt(),
                        request.evidenceJson(),
                        request.confidence(),
                        operatorId,
                        requestId,
                        traceId));
    }

    @Transactional
    public RiskOperationViews.Tag addDecisionTag(
            Scope scope,
            String decisionId,
            AddTag request,
            String operatorId,
            String requestId,
            String traceId) {
        requireWrite(operatorId, requestId);
        repository.requireDecision(scope, required(decisionId, "decisionId"));
        return RiskOperationViews.Tag.from(
                repository.addTag(
                        scope,
                        "DECISION",
                        decisionId,
                        tag(request),
                        operatorId,
                        requestId,
                        traceId));
    }

    @Transactional
    public RiskOperationViews.Tag addCaseTag(
            Scope scope,
            String caseId,
            AddTag request,
            String operatorId,
            String requestId,
            String traceId) {
        requireWrite(operatorId, requestId);
        repository.requireCase(scope, required(caseId, "caseId"));
        return RiskOperationViews.Tag.from(
                repository.addTag(
                        scope, "CASE", caseId, tag(request), operatorId, requestId, traceId));
    }

    private static String tag(AddTag request) {
        if (request == null) throw new IllegalArgumentException("request is required");
        String value = required(request.tagName(), "tagName").trim();
        if (value.length() > 64)
            throw new IllegalArgumentException("tagName must not exceed 64 characters");
        return value;
    }

    private static void requireWrite(String operatorId, String requestId) {
        required(operatorId, "trusted operatorId");
        required(requestId, "X-Request-Id");
    }

    private static String required(String value, String field) {
        if (value == null || value.isBlank())
            throw new IllegalArgumentException(field + " is required");
        return value;
    }

    private static String enumValue(String value, String fallback, String... allowed) {
        String normalized =
                value == null || value.isBlank() ? fallback : value.trim().toUpperCase();
        if (normalized == null || java.util.Arrays.stream(allowed).noneMatch(normalized::equals)) {
            throw new IllegalArgumentException("value is invalid: " + value);
        }
        return normalized;
    }
}
