import { QueryClient } from '@tanstack/react-query';
import type { Scope } from '@/types/control';

export const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      staleTime: 15_000,
      gcTime: 5 * 60_000,
      retry: 1,
      refetchOnWindowFocus: false,
    },
    mutations: { retry: false },
  },
});

const scopeKey = (scope: Scope) => [
  scope.tenantId,
  scope.workspaceId,
  scope.appId,
  scope.environmentId,
] as const;

export const controlQueryKeys = {
  all: ['control'] as const,
  scope: (scope: Scope) => ['control', 'scope', ...scopeKey(scope)] as const,
  ruleSets: (scope: Scope) => [...controlQueryKeys.scope(scope), 'rule-sets'] as const,
  rules: (scope: Scope, ruleSetId: string) => [
    ...controlQueryKeys.ruleSets(scope), ruleSetId, 'rules',
  ] as const,
  versions: (scope: Scope, ruleSetId: string, ruleId: string) => [
    ...controlQueryKeys.rules(scope, ruleSetId), ruleId, 'versions',
  ] as const,
  diagnostic: (scope: Scope, expression: string) => [
    ...controlQueryKeys.scope(scope), 'rule-diagnostic', expression,
  ] as const,
  releases: (scope: Scope) => [...controlQueryKeys.scope(scope), 'releases'] as const,
  credentials: (scope: Scope) => [...controlQueryKeys.scope(scope), 'credentials'] as const,
  productionOnboardings: (tenantId: string) => ['control', 'tenant', tenantId, 'production-onboardings'] as const,
  tenantLifecycleTasks: (tenantId: string) => ['control', 'tenant', tenantId, 'lifecycle-tasks'] as const,
  mfaStatus: () => ['control', 'account', 'mfa', 'status'] as const,
  accountSessions: () => ['control', 'account', 'security', 'sessions'] as const,
  tenantResources: (tenantId: string) => ['control', 'tenant', tenantId, 'resource-tree'] as const,
  runtimeAcks: (scope: Scope, releaseId: string) => [
    ...controlQueryKeys.releases(scope), releaseId, 'runtime-acks',
  ] as const,
  riskDecisions: (scope: Scope, filters?: Record<string, unknown>) => [
    ...controlQueryKeys.scope(scope), 'risk-decisions', filters || {},
  ] as const,
  riskDecision: (scope: Scope, decisionId: string) => [
    ...controlQueryKeys.scope(scope), 'risk-decisions', decisionId,
  ] as const,
  riskCases: (scope: Scope, filters?: Record<string, unknown>) => [
    ...controlQueryKeys.scope(scope), 'risk-cases', filters || {},
  ] as const,
  riskCase: (scope: Scope, caseId: string) => [
    ...controlQueryKeys.scope(scope), 'risk-cases', caseId,
  ] as const,
  plans: () => ['control', 'plans'] as const,
  entitlementOverrides: (tenantId: string) => ['control', 'tenant', tenantId, 'entitlement-overrides'] as const,
  usageSummary: (scope: Scope, period: string) => [
    ...controlQueryKeys.scope(scope), 'usage-summary', period,
  ] as const,
};

export function resetControlQueryState() {
  void queryClient.cancelQueries();
  queryClient.clear();
}
