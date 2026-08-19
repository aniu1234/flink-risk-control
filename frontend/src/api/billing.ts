import { controlApi as api } from './http';
import type { components } from './generated/entitlements';
import type { Scope } from '@/types/control';

export type PlanVersionView = components['schemas']['PlanVersion'];
export type TenantQuotaView = components['schemas']['TenantQuota'];
export type TenantEntitlementOverrideView = components['schemas']['TenantEntitlementOverride'];
export type UsageSummaryView = components['schemas']['UsageSummary'];
export type UsageMetricView = components['schemas']['UsageMetric'];
export type CreatePlanVersionRequest = components['schemas']['CreatePlanVersionRequest'];
export type UpsertOverrideRequest = components['schemas']['UpsertOverrideRequest'];

export const listPlanVersions = (signal?: AbortSignal) => api.get<unknown, PlanVersionView[]>('/plans', { signal });

export const createPlanVersion = (payload: CreatePlanVersionRequest) =>
  api.post<unknown, PlanVersionView>('/plans/versions', payload);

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

export const listEntitlementOverrides = (tenantId: string, signal?: AbortSignal) =>
  api.get<unknown, TenantEntitlementOverrideView[]>(`/tenants/${encodeURIComponent(tenantId)}/entitlement-overrides`, {
    signal,
  });

export const upsertEntitlementOverride = (tenantId: string, payload: UpsertOverrideRequest) =>
  api.post<unknown, TenantEntitlementOverrideView>(
    `/tenants/${encodeURIComponent(tenantId)}/entitlement-overrides`,
    payload,
  );
