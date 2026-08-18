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
