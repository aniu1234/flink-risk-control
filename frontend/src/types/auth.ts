import type { Scope } from './control';

export interface SessionView {
  accessToken: string;
  refreshToken: string;
  tokenType: string;
  jti: string;
  expiresInSeconds: number;
  refreshExpiresInSeconds: number;
  actorType: 'TENANT';
  userId: string;
  memberId: string;
  tenantId: string;
  workspaceId: string;
  appId: string;
  environment: string;
}

export type SessionPurpose = 'WEB' | 'ADMIN_API' | 'PLATFORM_ADMIN' | 'SUPPORT_TOOL' | 'EMERGENCY_TOOL';

export interface SessionRequest {
  memberId: string;
  workspaceId: string;
  appId: string;
  environment: string;
  sessionPurpose: SessionPurpose;
  expiresInSeconds: number;
  identityProvider: string;
  providerSubject: string;
}

export interface LoginRequest extends SessionRequest {
  identityAssertion: string;
}

export interface ScopeSelection extends Scope {}
export interface EnvironmentScope {
  environmentId: string;
  environment: string;
  status: string;
  current: boolean;
}
export interface ApplicationScope {
  appId: string;
  appCode: string;
  appName: string;
  status: string;
  environments: EnvironmentScope[];
}
export interface WorkspaceScope {
  workspaceId: string;
  workspaceCode: string;
  workspaceName: string;
  defaultWorkspace: boolean;
  applications: ApplicationScope[];
}
export interface TenantScope {
  tenantId: string;
  tenantCode: string;
  tenantName: string;
  status: string;
  memberId: string;
  workspaces: WorkspaceScope[];
}
export interface AvailableScopesView {
  userId: string;
  currentScope: ScopeSelection;
  tenants: TenantScope[];
}
export interface ServerMenu {
  key: string;
  path: string;
  label: string;
  icon: string;
  order: number;
  requiredPermission: string;
}
export interface CurrentAccessView {
  userId: string;
  scopeKey: string;
  allowedPermissions: string[];
  deniedPermissions: string[];
  menus: ServerMenu[];
}
