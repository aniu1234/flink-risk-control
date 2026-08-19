import { controlApi as api } from './http';
import type {
  CreateCredentialRequest,
  CreateProductionOnboardingRequest,
  CredentialSecretView,
  CredentialView,
  ProductionOnboardingView,
  Scope,
} from '@/types/control';

const credentialPath = (scope: Scope) =>
  `/tenants/${encodeURIComponent(scope.tenantId)}` +
  `/workspaces/${encodeURIComponent(scope.workspaceId)}/applications/${encodeURIComponent(scope.appId)}` +
  `/environments/${encodeURIComponent(scope.environmentId)}/credentials`;

export const listCredentials = (scope: Scope, signal?: AbortSignal) =>
  api.get<unknown, CredentialView[]>(credentialPath(scope), { signal });
export const createCredential = (scope: Scope, payload: CreateCredentialRequest) =>
  api.post<unknown, CredentialSecretView>(credentialPath(scope), payload);
export const rotateCredential = (scope: Scope, credentialId: string, reason: string) =>
  api.post<unknown, CredentialSecretView>(`${credentialPath(scope)}/${encodeURIComponent(credentialId)}/rotate`, {
    reason,
  });
export const revokeCredential = (scope: Scope, credentialId: string, reason: string) =>
  api.post<unknown, CredentialView>(`${credentialPath(scope)}/${encodeURIComponent(credentialId)}/revoke`, { reason });

const onboardingPath = (tenantId: string) => `/tenants/${encodeURIComponent(tenantId)}/production-onboardings`;
export const listProductionOnboardings = (tenantId: string, signal?: AbortSignal) =>
  api.get<unknown, ProductionOnboardingView[]>(onboardingPath(tenantId), { signal });
export const createProductionOnboarding = (tenantId: string, payload: CreateProductionOnboardingRequest) =>
  api.post<unknown, ProductionOnboardingView>(onboardingPath(tenantId), payload);
export const decideProductionOnboarding = (
  tenantId: string,
  taskId: string,
  decision: 'approve' | 'reject',
  comment: string,
) =>
  api.post<unknown, ProductionOnboardingView>(`${onboardingPath(tenantId)}/${encodeURIComponent(taskId)}/${decision}`, {
    comment,
  });
