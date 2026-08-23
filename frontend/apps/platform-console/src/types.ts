export interface PlatformSession {
  accessToken: string;
  refreshToken: string;
  tokenType: 'Bearer';
  jti: string;
  expiresInSeconds: number;
  refreshExpiresInSeconds: number;
  userId: string;
  memberId: string;
  actorType: 'PLATFORM';
  tenantId?: null;
  workspaceId?: null;
  appId?: null;
  environment?: null;
}

export interface PlatformLoginRequest {
  memberId: string;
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

export interface PlatformPlanVersion {
  planId: string;
  planVersionId: string;
  planCode: string;
  planName: string;
  planVersion: string;
  billingCycle: string;
  includedDecisions?: number;
  includedEvents?: number;
  maxQps?: number;
  limitType?: string;
  status: string;
  effectiveFrom?: string;
}

export interface CreatePlanVersionInput {
  planCode: string;
  planName: string;
  planVersion: string;
  billingCycle: string;
  currency: string;
  includedDecisions?: number;
  includedEvents?: number;
  maxQps?: number;
  limitType: string;
  versionReason: string;
}

export interface TenantEntitlementOverride {
  tenantEntitlementId: string;
  tenantId: string;
  entitlementCode: string;
  metricCode?: string;
  scopeType: string;
  limitType: string;
  softLimit?: number;
  hardLimit?: number;
  changeReason?: string;
  status: string;
}

export interface UpsertEntitlementOverrideInput {
  entitlementCode: string;
  scopeType: string;
  limitType: string;
  softLimit?: number;
  hardLimit?: number;
  changeReason: string;
}
