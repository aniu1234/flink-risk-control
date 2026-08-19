import type { SessionView } from '@/types/auth';

const SESSION_KEY = 'riskflow.auth.session';
const IDENTITY_KEY = 'riskflow.auth.identity';
const ASSERTION_KEY = 'riskflow.auth.assertion';
let scopeKey = '';

export interface StoredIdentity {
  identityProvider: string;
  providerSubject: string;
}

export function readSession(): SessionView | null {
  try {
    const value = localStorage.getItem(SESSION_KEY);
    return value ? (JSON.parse(value) as SessionView) : null;
  } catch {
    return null;
  }
}

export function writeSession(session: SessionView) {
  localStorage.setItem(SESSION_KEY, JSON.stringify(session));
  scopeKey = sessionScopeKey(session);
  window.dispatchEvent(new CustomEvent('riskflow:session-updated', { detail: session }));
}

export function clearSession() {
  localStorage.removeItem(SESSION_KEY);
  scopeKey = '';
  for (const key of Object.keys(localStorage)) {
    if (key.startsWith('riskflow.cache.') || key.startsWith('riskflow.console.scope.')) localStorage.removeItem(key);
  }
  window.dispatchEvent(new Event('riskflow:session-expired'));
}

export function accessToken() {
  return readSession()?.accessToken || '';
}
export function refreshToken() {
  return readSession()?.refreshToken || '';
}
export function activeScopeKey() {
  return scopeKey || (readSession() ? sessionScopeKey(readSession()!) : '');
}

export function setScopeKey(next: string) {
  const previous = activeScopeKey();
  if (previous && previous !== next) clearScopeCache(previous);
  scopeKey = next;
}

export function sessionScopeKey(session: SessionView) {
  return [session.tenantId, session.workspaceId, session.appId, session.environment].join(':');
}

export function writeIdentity(identity: StoredIdentity, assertion: string) {
  localStorage.setItem(IDENTITY_KEY, JSON.stringify(identity));
  sessionStorage.setItem(ASSERTION_KEY, assertion);
}

export function readIdentity(): StoredIdentity | null {
  try {
    const value = localStorage.getItem(IDENTITY_KEY);
    return value ? (JSON.parse(value) as StoredIdentity) : null;
  } catch {
    return null;
  }
}

export function readAssertion() {
  return sessionStorage.getItem(ASSERTION_KEY) || '';
}

export function rememberScope(userId: string, key: string) {
  localStorage.setItem(`riskflow.console.scope.${userId}`, key);
}

function clearScopeCache(key: string) {
  const prefix = `riskflow.cache.${key}.`;
  for (const storageKey of Object.keys(localStorage)) {
    if (storageKey.startsWith(prefix)) localStorage.removeItem(storageKey);
  }
}
