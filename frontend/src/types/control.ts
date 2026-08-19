import type { components } from '@/api/generated/control';

export interface Scope {
  tenantId: string;
  workspaceId: string;
  appId: string;
  environmentId: string;
}

export type RuleSetView = components['schemas']['RuleSetView'];
export type RuleView = components['schemas']['RuleView'];
export type RuleVersionView = components['schemas']['RuleVersionView'];
export type RuleDiagnosticView = components['schemas']['RuleDiagnosticView'];
export type ReleaseView = components['schemas']['ReleaseView'];
export type RuntimeAckView = components['schemas']['RuntimeAckView'];
export type CreateCredentialRequest = components['schemas']['CreateCredentialRequest'];
export type CredentialView = components['schemas']['CredentialView'];
export type CredentialSecretView = components['schemas']['CredentialSecretView'];
export type CreateProductionOnboardingRequest = components['schemas']['CreateProductionOnboardingRequest'];
export type ProductionOnboardingView = components['schemas']['ProductionOnboardingView'];
