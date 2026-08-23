import type {
  CreateTenantInput,
  CreatePlanVersionInput,
  PlatformLoginRequest,
  PlatformPlanVersion,
  PlatformSession,
  PlatformTenant,
  PlatformTenantPage,
  TenantEntitlementOverride,
  UpsertEntitlementOverrideInput,
} from './types';

const SESSION_KEY = 'riskflow.platform.session';

export function readSession(): PlatformSession | null {
  try {
    const value = localStorage.getItem(SESSION_KEY);
    if (!value) return null;
    const session = JSON.parse(value) as PlatformSession;
    if (session.actorType !== 'PLATFORM') {
      localStorage.removeItem(SESSION_KEY);
      return null;
    }
    return session;
  } catch {
    return null;
  }
}

export function clearSession() {
  localStorage.removeItem(SESSION_KEY);
}

async function parse<T>(response: Response): Promise<T> {
  if (response.ok) return response.json() as Promise<T>;
  let message = `请求失败 (${response.status})`;
  try {
    const body = (await response.json()) as { message?: string };
    if (body.message) message = body.message;
  } catch {
    // Keep the HTTP status fallback when the server returns an empty error body.
  }
  throw new Error(message);
}

function headers(session: PlatformSession, requestId = crypto.randomUUID()) {
  return {
    Authorization: `Bearer ${session.accessToken}`,
    'Content-Type': 'application/json',
    'X-Request-Id': requestId,
    'X-Trace-Id': crypto.randomUUID(),
  };
}

export async function login(input: PlatformLoginRequest): Promise<PlatformSession> {
  const response = await fetch('/api/v1/auth/sessions', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      'X-Request-Id': crypto.randomUUID(),
      'X-Trace-Id': crypto.randomUUID(),
      'X-RiskFlow-Identity-Assertion': input.identityAssertion,
      'X-RiskFlow-Device-Id': crypto.randomUUID(),
      'X-RiskFlow-Device-Name': 'RiskFlow Platform Console',
    },
    body: JSON.stringify({
      memberId: input.memberId,
      identityProvider: input.identityProvider,
      providerSubject: input.providerSubject,
      sessionPurpose: 'PLATFORM_ADMIN',
      expiresInSeconds: 900,
    }),
  });
  const session = await parse<PlatformSession>(response);
  if (session.actorType !== 'PLATFORM') throw new Error('服务端未返回平台管理会话');
  localStorage.setItem(SESSION_KEY, JSON.stringify(session));
  return session;
}

export function listTenants(session: PlatformSession, keyword: string, status: string, page: number) {
  const query = new URLSearchParams({ page: String(page), pageSize: '20' });
  if (keyword.trim()) query.set('keyword', keyword.trim());
  if (status) query.set('status', status);
  return fetch(`/api/v1/platform/tenants?${query}`, { headers: headers(session) }).then(parse<PlatformTenantPage>);
}

export function getTenant(session: PlatformSession, tenantId: string) {
  return fetch(`/api/v1/platform/tenants/${encodeURIComponent(tenantId)}`, { headers: headers(session) }).then(
    parse<PlatformTenant>,
  );
}

export function createTenant(session: PlatformSession, input: CreateTenantInput) {
  return fetch('/api/v1/platform/tenants', {
    method: 'POST',
    headers: headers(session),
    body: JSON.stringify(input),
  }).then(parse<PlatformTenant>);
}

export function changeTenantLifecycle(session: PlatformSession, tenantId: string, operation: string, reason: string) {
  return fetch(`/api/v1/platform/tenants/${encodeURIComponent(tenantId)}/lifecycle-tasks`, {
    method: 'POST',
    headers: headers(session),
    body: JSON.stringify({ operation, reason }),
  }).then(parse<{ taskId: string }>);
}

export function listPlanVersions(session: PlatformSession) {
  return fetch('/api/v1/platform/plans', { headers: headers(session) }).then(parse<PlatformPlanVersion[]>);
}

export function createPlanVersion(session: PlatformSession, input: CreatePlanVersionInput) {
  return fetch('/api/v1/platform/plans/versions', {
    method: 'POST',
    headers: headers(session),
    body: JSON.stringify(input),
  }).then(parse<PlatformPlanVersion>);
}

export function listTenantEntitlementOverrides(session: PlatformSession, tenantId: string) {
  return fetch(`/api/v1/platform/tenants/${encodeURIComponent(tenantId)}/entitlement-overrides`, {
    headers: headers(session),
  }).then(parse<TenantEntitlementOverride[]>);
}

export function upsertTenantEntitlementOverride(
  session: PlatformSession,
  tenantId: string,
  input: UpsertEntitlementOverrideInput,
) {
  return fetch(`/api/v1/platform/tenants/${encodeURIComponent(tenantId)}/entitlement-overrides`, {
    method: 'POST',
    headers: headers(session),
    body: JSON.stringify(input),
  }).then(parse<TenantEntitlementOverride>);
}
