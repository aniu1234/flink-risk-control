import { createContext, useContext, useMemo, useState, type ReactNode } from 'react';
import type { Scope } from '@/types/control';

const STORAGE_KEY = 'riskflow.console.scope';
const emptyScope: Scope = { tenantId: '', workspaceId: '', appId: '', environmentId: '' };
interface ScopeContextValue { scope: Scope; updateScope: (patch: Partial<Scope>) => void; ready: boolean; }
const ScopeContext = createContext<ScopeContextValue | null>(null);

export function ScopeProvider({ children }: { children: ReactNode }) {
  const [scope, setScope] = useState<Scope>(() => {
    try { return { ...emptyScope, ...JSON.parse(localStorage.getItem(STORAGE_KEY) || '{}') }; }
    catch { return emptyScope; }
  });
  const value = useMemo<ScopeContextValue>(() => ({
    scope,
    ready: Object.values(scope).every(Boolean),
    updateScope: (patch) => setScope((current) => {
      const next = { ...current, ...patch };
      localStorage.setItem(STORAGE_KEY, JSON.stringify(next));
      return next;
    }),
  }), [scope]);
  return <ScopeContext.Provider value={value}>{children}</ScopeContext.Provider>;
}

export function useScope() {
  const value = useContext(ScopeContext);
  if (!value) throw new Error('useScope must be used inside ScopeProvider');
  return value;
}
