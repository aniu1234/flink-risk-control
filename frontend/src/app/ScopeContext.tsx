import { createContext, useContext, useMemo, type ReactNode } from 'react';
import type { Scope } from '@/types/control';
import { useAuth } from './AuthContext';

const emptyScope: Scope = { tenantId: '', workspaceId: '', appId: '', environmentId: '' };
interface ScopeContextValue {
  scope: Scope;
  updateScope: (patch: Partial<Scope>) => void;
  ready: boolean;
}
const ScopeContext = createContext<ScopeContextValue | null>(null);

export function ScopeProvider({ children }: { children: ReactNode }) {
  const { session, switchScope, status } = useAuth();
  const scope: Scope = session
    ? {
        tenantId: session.tenantId,
        workspaceId: session.workspaceId,
        appId: session.appId,
        environmentId: session.environment,
      }
    : emptyScope;
  const value = useMemo<ScopeContextValue>(
    () => ({
      scope,
      ready: status === 'authenticated' && Object.values(scope).every(Boolean),
      updateScope: (patch) => {
        void switchScope({ ...scope, ...patch });
      },
    }),
    [scope, status, switchScope],
  );
  return <ScopeContext.Provider value={value}>{children}</ScopeContext.Provider>;
}

export function useScope() {
  const value = useContext(ScopeContext);
  if (!value) throw new Error('useScope must be used inside ScopeProvider');
  return value;
}
