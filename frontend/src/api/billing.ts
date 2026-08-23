import { controlApi as api } from './http';
import type { components } from './generated/entitlements';
import type { Scope } from '@/types/control';

export type TenantQuotaView = components['schemas']['TenantQuota'];
export type UsageSummaryView = components['schemas']['UsageSummary'];
export type UsageMetricView = components['schemas']['UsageMetric'];

export const getTenantQuota = (scope: Scope, signal?: AbortSignal) =>
  api.get<unknown, TenantQuotaView>(`/tenants/${encodeURIComponent(scope.tenantId)}/quota`, {
    params: { workspaceId: scope.workspaceId, appId: scope.appId, environmentId: scope.environmentId },
    signal,
  });

export const getUsageSummary = (scope: Scope, period: string, signal?: AbortSignal) =>
  api.get<unknown, UsageSummaryView>(`/tenants/${encodeURIComponent(scope.tenantId)}/usage-summary`, {
    params: { workspaceId: scope.workspaceId, appId: scope.appId, environmentId: scope.environmentId, period },
    signal,
  });
