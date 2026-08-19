package com.qinyadan.risk.control.entitlement.application;

import com.qinyadan.risk.control.entitlement.api.QuotaViews.TenantQuotaView;
import com.qinyadan.risk.control.entitlement.api.UsageViews.UsageMetricView;
import com.qinyadan.risk.control.entitlement.api.UsageViews.UsageSummaryView;
import com.qinyadan.risk.control.entitlement.infrastructure.UsageQueryRepository;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UsageQueryApplicationService {
    private final UsageQueryRepository repository;
    private final QuotaEntitlementApplicationService entitlementService;

    public UsageQueryApplicationService(
            UsageQueryRepository repository,
            QuotaEntitlementApplicationService entitlementService) {
        this.repository = repository;
        this.entitlementService = entitlementService;
    }

    @Transactional(readOnly = true)
    public UsageSummaryView summary(
            String tenantId,
            String workspaceId,
            String appId,
            String environmentId,
            String periodValue) {
        require(tenantId, "tenantId");
        require(workspaceId, "workspaceId");
        require(appId, "appId");
        require(environmentId, "environmentId");
        YearMonth period;
        try {
            period =
                    periodValue == null || periodValue.isBlank()
                            ? YearMonth.now(ZoneOffset.UTC)
                            : YearMonth.parse(periodValue);
        } catch (RuntimeException failure) {
            throw new IllegalArgumentException("period must use YYYY-MM");
        }
        TenantQuotaView decision =
                entitlementService.resolve(tenantId, workspaceId, appId, environmentId);
        TenantQuotaView event =
                entitlementService.resolveEvent(tenantId, workspaceId, appId, environmentId);
        Map<String, Long> totals =
                repository.totals(tenantId, workspaceId, appId, environmentId, period.toString());
        List<UsageMetricView> metrics =
                List.of(
                        metric(
                                "decision.sync.request",
                                "同步决策",
                                totals.getOrDefault("decision.sync.request", 0L),
                                decision,
                                period),
                        metric(
                                "event.ingested",
                                "接收事件",
                                totals.getOrDefault("event.ingested", 0L),
                                event,
                                period));
        return new UsageSummaryView(
                tenantId,
                workspaceId,
                appId,
                environmentId,
                period.toString(),
                decision.planCode(),
                decision.planVersion(),
                decision.subscriptionStatus(),
                decision.effectiveTo(),
                metrics);
    }

    private static UsageMetricView metric(
            String code, String name, long used, TenantQuotaView quota, YearMonth period) {
        Long limit = quota.hardLimit();
        Long remaining = limit == null ? null : Math.max(0L, limit - used);
        return new UsageMetricView(
                code,
                name,
                "COUNT",
                used,
                limit,
                remaining,
                ratio(used, limit),
                forecast(used, period),
                threshold(used, limit),
                quota.limitType());
    }

    static double ratio(long used, Long limit) {
        if (limit == null) return 0D;
        if (limit == 0L) return used == 0L ? 0D : 100D;
        return Math.round((used * 10000D / limit)) / 100D;
    }

    static long forecast(long used, YearMonth period) {
        YearMonth current = YearMonth.now(ZoneOffset.UTC);
        if (!period.equals(current)) return used;
        int elapsed = Math.max(1, LocalDate.now(ZoneOffset.UTC).getDayOfMonth());
        return Math.round(used * (double) period.lengthOfMonth() / elapsed);
    }

    static Integer threshold(long used, Long limit) {
        if (limit == null || limit <= 0) return used > 0 ? 100 : null;
        double value = used * 100D / limit;
        if (value >= 100D) return 100;
        if (value >= 85D) return 85;
        if (value >= 70D) return 70;
        return null;
    }

    private static void require(String value, String field) {
        if (value == null || value.isBlank())
            throw new IllegalArgumentException(field + " must not be blank");
    }
}
