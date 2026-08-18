import axios from 'axios';
import type { ReleaseView, RuleDiagnosticView, RuleSetView, RuleVersionView, RuleView, RuntimeAckView, Scope } from '@/types/control';

const api = axios.create({ baseURL: '/api/v1', timeout: 15000 });
api.interceptors.request.use((config) => {
  const token = localStorage.getItem('riskflow.accessToken');
  if (token) config.headers.Authorization = `Bearer ${token}`;
  config.headers['X-Request-Id'] = crypto.randomUUID();
  return config;
});
api.interceptors.response.use((response) => response.data, (error) =>
  Promise.reject(new Error(error.response?.data?.message || error.message || '请求失败')));

const path = (scope: Scope) => `/tenants/${encodeURIComponent(scope.tenantId)}` +
  `/workspaces/${encodeURIComponent(scope.workspaceId)}/apps/${encodeURIComponent(scope.appId)}` +
  `/environments/${encodeURIComponent(scope.environmentId)}`;

export const listRuleSets = (scope: Scope) => api.get<unknown, RuleSetView[]>(`${path(scope)}/rule-sets`);
export const createRuleSet = (scope: Scope, payload: Record<string, unknown>) => api.post<unknown, RuleSetView>(`${path(scope)}/rule-sets`, payload);
export const listRules = (scope: Scope, ruleSetId: string) => api.get<unknown, RuleView[]>(`${path(scope)}/rule-sets/${ruleSetId}/rules`);
export const createRule = (scope: Scope, ruleSetId: string, payload: Record<string, unknown>) => api.post<unknown, RuleView>(`${path(scope)}/rule-sets/${ruleSetId}/rules`, payload);
export const listRuleVersions = (scope: Scope, ruleSetId: string, ruleId: string) => api.get<unknown, RuleVersionView[]>(`${path(scope)}/rule-sets/${ruleSetId}/rules/${ruleId}/versions`);
export const createRuleVersion = (scope: Scope, ruleSetId: string, ruleId: string, payload: Record<string, unknown>) => api.post<unknown, RuleVersionView>(`${path(scope)}/rule-sets/${ruleSetId}/rules/${ruleId}/versions`, payload);
export const validateRuleVersion = (scope: Scope, ruleSetId: string, ruleId: string, versionNo: number) => api.post<unknown, RuleVersionView>(`${path(scope)}/rule-sets/${ruleSetId}/rules/${ruleId}/versions/${versionNo}/validate`);
export const diagnoseRule = (scope: Scope, expression: string, sampleJson?: string) => api.post<unknown, RuleDiagnosticView>(`${path(scope)}/rule-sets/diagnostics`, { expression, sampleJson });
export const listReleases = (scope: Scope) => api.get<unknown, ReleaseView[]>(`${path(scope)}/releases`);
export const createRelease = (scope: Scope, payload: Record<string, unknown>) => api.post<unknown, ReleaseView>(`${path(scope)}/releases`, payload);
export const validateRelease = (scope: Scope, id: string) => api.post<unknown, ReleaseView>(`${path(scope)}/releases/${id}/validate`);
export const deployRelease = (scope: Scope, id: string) => api.post<unknown, ReleaseView>(`${path(scope)}/releases/${id}/deploy`);
export const listRuntimeAcks = (scope: Scope, id: string) => api.get<unknown, RuntimeAckView[]>(`${path(scope)}/releases/${id}/acks`);
