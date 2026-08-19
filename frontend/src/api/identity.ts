import axios from 'axios';
import { controlApi } from './http';
import type { AvailableScopesView, CurrentAccessView, SessionRequest, SessionView } from '@/types/auth';
import type { components } from './generated/control';

export type AccountSessionView = components['schemas']['AccountSessionView'];

const deviceIdentity = () => {
  const key = 'riskflow.device.id';
  let id = localStorage.getItem(key);
  if (!id) {
    id = crypto.randomUUID();
    localStorage.setItem(key, id);
  }
  const platform = navigator.platform || 'Web';
  return { 'X-RiskFlow-Device-Id': id, 'X-RiskFlow-Device-Name': `${platform} · RiskFlow Console` };
};

const requestHeaders = () => ({
  'X-Request-Id': crypto.randomUUID(),
  'X-Trace-Id': crypto.randomUUID(),
  ...deviceIdentity(),
});

export async function createSession(request: SessionRequest, identityAssertion: string) {
  const response = await axios.post<SessionView>('/api/v1/auth/sessions', request, {
    headers: { ...requestHeaders(), 'X-RiskFlow-Identity-Assertion': identityAssertion },
  });
  return response.data;
}

export async function refreshSession(refreshToken: string) {
  const response = await axios.post<SessionView>(
    '/api/v1/auth/sessions/refresh',
    { refreshToken },
    { headers: requestHeaders() },
  );
  return response.data;
}

export async function revokeSession(accessToken: string) {
  await axios.delete('/api/v1/auth/sessions/current', {
    headers: { ...requestHeaders(), Authorization: `Bearer ${accessToken}` },
  });
}

export const getAvailableScopes = () => controlApi.get<unknown, AvailableScopesView>('/me/scopes');
export const getCurrentAccess = () => controlApi.get<unknown, CurrentAccessView>('/me/access');
export const getAccountSessions = (signal?: AbortSignal) =>
  controlApi.get<unknown, AccountSessionView[]>('/account/security/sessions', { signal });
export const revokeAccountSession = (sessionId: string) =>
  controlApi.delete(`/account/security/sessions/${encodeURIComponent(sessionId)}`, {
    data: { reason: 'USER_REMOTE_REVOKE' },
  });
