export interface PlatformSession {
  accessToken: string;
  refreshToken: string;
  userId: string;
  tenantId: string;
  expiresAt: string;
}

export interface PlatformLoginRequest {
  memberId: string;
  workspaceId: string;
  appId: string;
  environment: string;
  identityProvider: string;
  providerSubject: string;
  identityAssertion: string;
}

export type TenantStatus = 'PENDING' | 'TRIAL' | 'ACTIVE' | 'PAUSED' | 'SUSPENDED' | 'RESTRICTED' | 'CLOSED';

export interface PlatformTenant {
  tenantId: string;
  tenantCode: string;
  tenantName: string;
  displayName: string;
  tenantType: string;
  tenantTier: string;
  isolationLevel: string;
  status: TenantStatus;
  industry?: string;
  region: string;
  timezone: string;
  contactName?: string;
  contactEmail?: string;
  contactPhone?: string;
  workspaceCount: number;
  applicationCount: number;
  environmentCount: number;
  memberCount: number;
  trialEndAt?: string;
  activatedAt?: string;
  createdAt: string;
  updatedAt: string;
}

export interface PlatformTenantPage {
  items: PlatformTenant[];
  total: number;
  page: number;
  pageSize: number;
  statusCounts: Record<string, number>;
}

export interface CreateTenantInput {
  tenantCode: string;
  tenantName: string;
  displayName: string;
  tenantType: string;
  tenantTier: string;
  isolationLevel: string;
  industry: string;
  region: string;
  timezone: string;
  contactName: string;
  contactEmail: string;
  contactPhone: string;
}
