import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from 'react';
import { createSession, getAvailableScopes, getCurrentAccess, refreshSession, revokeSession } from '@/api/identity';
import {
  clearSession,
  readAssertion,
  readIdentity,
  readSession,
  rememberScope,
  sessionScopeKey,
  setScopeKey,
  writeIdentity,
  writeSession,
} from './sessionStore';
import type { AvailableScopesView, CurrentAccessView, LoginRequest, ScopeSelection, SessionView } from '@/types/auth';
import { resetControlQueryState } from '@/api/query';

type AuthStatus = 'booting' | 'anonymous' | 'authenticated' | 'switching';
interface AuthContextValue {
  status: AuthStatus;
  session: SessionView | null;
  scopes: AvailableScopesView | null;
  access: CurrentAccessView | null;
  login: (request: LoginRequest) => Promise<void>;
  logout: () => Promise<void>;
  switchScope: (scope: ScopeSelection) => Promise<void>;
  reloadAccess: () => Promise<void>;
}

const AuthContext = createContext<AuthContextValue | null>(null);
let bootstrapPromise: Promise<SessionView | null> | null = null;

async function bootstrapSession() {
  const stored = readSession();
  if (!stored?.refreshToken) return null;
  try {
    const refreshed = await refreshSession(stored.refreshToken);
    writeSession(refreshed);
    return refreshed;
  } catch {
    clearSession();
    return null;
  }
}

export function AuthProvider({ children }: { children: ReactNode }) {
  const [status, setStatus] = useState<AuthStatus>('booting');
  const [session, setSession] = useState<SessionView | null>(null);
  const [scopes, setScopes] = useState<AvailableScopesView | null>(null);
  const [access, setAccess] = useState<CurrentAccessView | null>(null);

  const loadIdentity = useCallback(async (nextSession: SessionView) => {
    writeSession(nextSession);
    setScopeKey(sessionScopeKey(nextSession));
    rememberScope(nextSession.userId, sessionScopeKey(nextSession));
    const [nextScopes, nextAccess] = await Promise.all([getAvailableScopes(), getCurrentAccess()]);
    setSession(nextSession);
    setScopes(nextScopes);
    setAccess(nextAccess);
    setStatus('authenticated');
  }, []);

  useEffect(() => {
    let active = true;
    bootstrapPromise ||= bootstrapSession();
    bootstrapPromise.then(async (stored) => {
      if (!active) return;
      if (!stored) {
        setStatus('anonymous');
        return;
      }
      try {
        await loadIdentity(stored);
      } catch {
        if (active) {
          clearSession();
          setStatus('anonymous');
        }
      }
    });
    const expired = () => {
      if (!active) return;
      resetControlQueryState();
      setSession(null);
      setScopes(null);
      setAccess(null);
      setStatus('anonymous');
    };
    const updated = (event: Event) => {
      const next = (event as CustomEvent<SessionView>).detail;
      if (active && next) setSession(next);
    };
    window.addEventListener('riskflow:session-expired', expired);
    window.addEventListener('riskflow:session-updated', updated);
    return () => {
      active = false;
      window.removeEventListener('riskflow:session-expired', expired);
      window.removeEventListener('riskflow:session-updated', updated);
    };
  }, [loadIdentity]);

  const login = useCallback(
    async (request: LoginRequest) => {
      resetControlQueryState();
      setStatus('booting');
      try {
        writeIdentity(
          { identityProvider: request.identityProvider, providerSubject: request.providerSubject },
          request.identityAssertion,
        );
        const next = await createSession(
          {
            memberId: request.memberId,
            workspaceId: request.workspaceId,
            appId: request.appId,
            environment: request.environment,
            sessionPurpose: request.sessionPurpose,
            expiresInSeconds: request.expiresInSeconds,
            identityProvider: request.identityProvider,
            providerSubject: request.providerSubject,
          },
          request.identityAssertion,
        );
        await loadIdentity(next);
      } catch (error) {
        clearSession();
        setStatus('anonymous');
        throw error;
      }
    },
    [loadIdentity],
  );

  const logout = useCallback(async () => {
    const current = readSession();
    try {
      if (current?.accessToken) await revokeSession(current.accessToken);
    } finally {
      resetControlQueryState();
      clearSession();
      setSession(null);
      setScopes(null);
      setAccess(null);
      setStatus('anonymous');
    }
  }, []);

  const switchScope = useCallback(
    async (target: ScopeSelection) => {
      if (!session || !scopes) throw new Error('会话尚未就绪');
      const tenant = scopes.tenants.find((item) => item.tenantId === target.tenantId);
      if (!tenant) throw new Error('目标租户不在当前用户可用范围内');
      const identity = readIdentity();
      const assertion = readAssertion();
      if (!identity || !assertion) throw new Error('切换作用域需要重新完成身份认证');
      resetControlQueryState();
      setStatus('switching');
      try {
        const previous = session;
        const next = await createSession(
          {
            memberId: tenant.memberId,
            workspaceId: target.workspaceId,
            appId: target.appId,
            environment: target.environmentId,
            sessionPurpose: 'WEB',
            expiresInSeconds: 900,
            identityProvider: identity.identityProvider,
            providerSubject: identity.providerSubject,
          },
          assertion,
        );
        setScopeKey(sessionScopeKey(next));
        await loadIdentity(next);
        void revokeSession(previous.accessToken).catch(() => undefined);
      } catch (error) {
        setStatus('authenticated');
        throw error;
      }
    },
    [loadIdentity, scopes, session],
  );

  const reloadAccess = useCallback(async () => {
    setAccess(await getCurrentAccess());
  }, []);

  const value = useMemo<AuthContextValue>(
    () => ({
      status,
      session,
      scopes,
      access,
      login,
      logout,
      switchScope,
      reloadAccess,
    }),
    [status, session, scopes, access, login, logout, switchScope, reloadAccess],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const value = useContext(AuthContext);
  if (!value) throw new Error('useAuth must be used inside AuthProvider');
  return value;
}
