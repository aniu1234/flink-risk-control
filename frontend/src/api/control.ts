import { controlApi as api } from './http';
import type {
  ReleaseView,
  RuleDiagnosticView,
  RuleSetView,
  RuleVersionView,
  RuleView,
  RuntimeAckView,
  Scope,
} from '@/types/control';

const path = (scope: Scope) =>
  `/tenants/${encodeURIComponent(scope.tenantId)}` +
  `/workspaces/${encodeURIComponent(scope.workspaceId)}/apps/${encodeURIComponent(scope.appId)}` +
  `/environments/${encodeURIComponent(scope.environmentId)}`;

export const listRuleSets = (scope: Scope, signal?: AbortSignal) =>
  api.get<unknown, RuleSetView[]>(`${path(scope)}/rule-sets`, { signal });
export const createRuleSet = (scope: Scope, payload: Record<string, unknown>) =>
  api.post<unknown, RuleSetView>(`${path(scope)}/rule-sets`, payload);
export const listRules = (scope: Scope, ruleSetId: string, signal?: AbortSignal) =>
  api.get<unknown, RuleView[]>(`${path(scope)}/rule-sets/${ruleSetId}/rules`, { signal });
export const createRule = (scope: Scope, ruleSetId: string, payload: Record<string, unknown>) =>
  api.post<unknown, RuleView>(`${path(scope)}/rule-sets/${ruleSetId}/rules`, payload);
export const listRuleVersions = (scope: Scope, ruleSetId: string, ruleId: string, signal?: AbortSignal) =>
  api.get<unknown, RuleVersionView[]>(`${path(scope)}/rule-sets/${ruleSetId}/rules/${ruleId}/versions`, { signal });
export const createRuleVersion = (scope: Scope, ruleSetId: string, ruleId: string, payload: Record<string, unknown>) =>
  api.post<unknown, RuleVersionView>(`${path(scope)}/rule-sets/${ruleSetId}/rules/${ruleId}/versions`, payload);
export const validateRuleVersion = (scope: Scope, ruleSetId: string, ruleId: string, versionNo: number) =>
  api.post<unknown, RuleVersionView>(
    `${path(scope)}/rule-sets/${ruleSetId}/rules/${ruleId}/versions/${versionNo}/validate`,
  );
export const diagnoseRule = (scope: Scope, expression: string, sampleJson?: string, signal?: AbortSignal) =>
  api.post<unknown, RuleDiagnosticView>(`${path(scope)}/rule-sets/diagnostics`, { expression, sampleJson }, { signal });
export const listReleases = (scope: Scope, signal?: AbortSignal) =>
  api.get<unknown, ReleaseView[]>(`${path(scope)}/releases`, { signal });
export const createRelease = (scope: Scope, payload: Record<string, unknown>) =>
  api.post<unknown, ReleaseView>(`${path(scope)}/releases`, payload);
export const validateRelease = (scope: Scope, id: string) =>
  api.post<unknown, ReleaseView>(`${path(scope)}/releases/${id}/validate`);
export const deployRelease = (scope: Scope, id: string) =>
  api.post<unknown, ReleaseView>(`${path(scope)}/releases/${id}/deploy`);
export const rollbackRelease = (scope: Scope, id: string) =>
  api.post<unknown, ReleaseView>(`${path(scope)}/releases/${id}/rollback`);
export const listRuntimeAcks = (scope: Scope, id: string, signal?: AbortSignal) =>
  api.get<unknown, RuntimeAckView[]>(`${path(scope)}/releases/${id}/acks`, { signal });
