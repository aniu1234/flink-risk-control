import { controlApi as api } from './http';
import type { components, operations } from './generated/risk-operations';
import type { Scope } from '@/types/control';

export type DecisionView = components['schemas']['Decision'];
export type DecisionPageView = components['schemas']['DecisionPage'];
export type DecisionDetailView = components['schemas']['DecisionDetail'];
export type RiskCaseView = components['schemas']['RiskCase'];
export type CasePageView = components['schemas']['CasePage'];
export type RiskTagView = components['schemas']['Tag'];
export type DecisionFilters = NonNullable<operations['listRiskDecisions']['parameters']['query']>;
export type CaseFilters = NonNullable<operations['listRiskCases']['parameters']['query']>;
export type CreateCaseRequest = components['schemas']['CreateCaseRequest'];
export type CreateFeedbackRequest = components['schemas']['CreateFeedbackRequest'];
export type CreateDispositionRequest = components['schemas']['CreateDispositionRequest'];
export type TransitionCaseRequest = components['schemas']['TransitionCaseRequest'];

export interface RiskCaseDetailView {
  riskCase: RiskCaseView;
  decisionIds: string[];
  transitions: Array<Record<string, unknown>>;
  tags: RiskTagView[];
}

const riskOperationsPath = (scope: Scope) =>
  `/tenants/${encodeURIComponent(scope.tenantId)}` +
  `/workspaces/${encodeURIComponent(scope.workspaceId)}` +
  `/apps/${encodeURIComponent(scope.appId)}` +
  `/environments/${encodeURIComponent(scope.environmentId)}/risk-operations`;

export const listRiskDecisions = (scope: Scope, filters: DecisionFilters, signal?: AbortSignal) =>
  api.get<unknown, DecisionPageView>(`${riskOperationsPath(scope)}/decisions`, { params: filters, signal });

export const getRiskDecision = (scope: Scope, decisionId: string, signal?: AbortSignal) =>
  api.get<unknown, DecisionDetailView>(
    `${riskOperationsPath(scope)}/decisions/${encodeURIComponent(decisionId)}`,
    { signal },
  );

export const createRiskCase = (scope: Scope, decisionId: string, payload: CreateCaseRequest) =>
  api.post<unknown, RiskCaseView>(
    `${riskOperationsPath(scope)}/decisions/${encodeURIComponent(decisionId)}/cases`, payload,
  );

export const createManualFeedback = (scope: Scope, decisionId: string, payload: CreateFeedbackRequest) =>
  api.post(
    `${riskOperationsPath(scope)}/decisions/${encodeURIComponent(decisionId)}/feedback`, payload,
  );

export const createDecisionDisposition = (scope: Scope, decisionId: string, payload: CreateDispositionRequest) =>
  api.post(
    `${riskOperationsPath(scope)}/decisions/${encodeURIComponent(decisionId)}/dispositions`, payload,
  );

export const addDecisionRiskTag = (scope: Scope, decisionId: string, tagName: string) =>
  api.post<unknown, RiskTagView>(
    `${riskOperationsPath(scope)}/decisions/${encodeURIComponent(decisionId)}/tags`, { tagName },
  );

export const listRiskCases = (scope: Scope, filters: CaseFilters, signal?: AbortSignal) =>
  api.get<unknown, CasePageView>(`${riskOperationsPath(scope)}/cases`, { params: filters, signal });

export const getRiskCase = (scope: Scope, caseId: string, signal?: AbortSignal) =>
  api.get<unknown, RiskCaseDetailView>(
    `${riskOperationsPath(scope)}/cases/${encodeURIComponent(caseId)}`, { signal },
  );

export const transitionRiskCase = (scope: Scope, caseId: string, payload: TransitionCaseRequest) =>
  api.post<unknown, RiskCaseView>(
    `${riskOperationsPath(scope)}/cases/${encodeURIComponent(caseId)}/transitions`, payload,
  );

export const addCaseRiskTag = (scope: Scope, caseId: string, tagName: string) =>
  api.post<unknown, RiskTagView>(
    `${riskOperationsPath(scope)}/cases/${encodeURIComponent(caseId)}/tags`, { tagName },
  );
