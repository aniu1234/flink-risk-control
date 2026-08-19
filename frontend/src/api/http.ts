import axios, { AxiosError, type InternalAxiosRequestConfig } from 'axios';
import { accessToken, activeScopeKey, clearSession, refreshToken, writeSession } from '@/app/sessionStore';
import type { SessionView } from '@/types/auth';

type RiskFlowRequest = InternalAxiosRequestConfig & { riskflowRetried?: boolean; riskflowScopeKey?: string };

export const controlApi = axios.create({ baseURL: '/api/v1', timeout: 15000 });
let refreshPromise: Promise<SessionView> | null = null;

controlApi.interceptors.request.use((config) => {
  const request = config as RiskFlowRequest;
  const token = accessToken();
  if (token) request.headers.Authorization = `Bearer ${token}`;
  request.headers['X-Request-Id'] = crypto.randomUUID();
  request.headers['X-Trace-Id'] = crypto.randomUUID();
  request.riskflowScopeKey = activeScopeKey();
  return request;
});

controlApi.interceptors.response.use(
  (response) => {
    const request = response.config as RiskFlowRequest;
    if (request.riskflowScopeKey && request.riskflowScopeKey !== activeScopeKey()) {
      return Promise.reject(new Error('作用域已切换，已忽略旧请求结果'));
    }
    return response.data;
  },
  async (failure: AxiosError<{ message?: string }>) => {
    const request = failure.config as RiskFlowRequest | undefined;
    if (failure.response?.status === 401 && request && !request.riskflowRetried && refreshToken()) {
      request.riskflowRetried = true;
      try {
        refreshPromise ||= axios
          .post<SessionView>(
            '/api/v1/auth/sessions/refresh',
            { refreshToken: refreshToken() },
            { headers: { 'X-Request-Id': crypto.randomUUID(), 'X-Trace-Id': crypto.randomUUID() } },
          )
          .then((response) => response.data)
          .then((session) => {
            writeSession(session);
            return session;
          })
          .finally(() => {
            refreshPromise = null;
          });
        await refreshPromise;
        return controlApi(request);
      } catch {
        clearSession();
      }
    }
    return Promise.reject(new Error(failure.response?.data?.message || failure.message || '请求失败'));
  },
);
