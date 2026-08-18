import axios from 'axios';
import { controlApi } from './http';
import type { AvailableScopesView, CurrentAccessView, SessionRequest, SessionView } from '@/types/auth';

const requestHeaders = () => ({ 'X-Request-Id': crypto.randomUUID(), 'X-Trace-Id': crypto.randomUUID() });

export async function createSession(request: SessionRequest, identityAssertion: string) {
  const response = await axios.post<SessionView>('/api/v1/auth/sessions', request, {
    headers: { ...requestHeaders(), 'X-RiskFlow-Identity-Assertion': identityAssertion },
  });
  return response.data;
}

export async function refreshSession(refreshToken: string) {
  const response = await axios.post<SessionView>('/api/v1/auth/sessions/refresh', { refreshToken }, { headers: requestHeaders() });
  return response.data;
}

export async function revokeSession(accessToken: string) {
  await axios.delete('/api/v1/auth/sessions/current', {
    headers: { ...requestHeaders(), Authorization: `Bearer ${accessToken}` },
  });
}

export const getAvailableScopes = () => controlApi.get<unknown, AvailableScopesView>('/me/scopes');
export const getCurrentAccess = () => controlApi.get<unknown, CurrentAccessView>('/me/access');
