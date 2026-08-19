import { controlApi as api } from './http';
import type { components } from './generated/control';

export type MfaStatusView = components['schemas']['MfaStatusView'];
export type TotpEnrollmentView = components['schemas']['TotpEnrollmentView'];
export type CreateStepUpGrantRequest = components['schemas']['CreateStepUpGrantRequest'];
export type StepUpGrantView = components['schemas']['StepUpGrantView'];

export const getMfaStatus = (signal?: AbortSignal) =>
  api.get<unknown, MfaStatusView>('/account/mfa/status', { signal });
export const enrollTotp = (factorName = 'RiskFlow Authenticator') =>
  api.post<unknown, TotpEnrollmentView>('/account/mfa/totp/enrollments', undefined, { params: { factorName } });
export const activateTotp = (factorId: string, code: string) =>
  api.post(`/account/mfa/totp/enrollments/${encodeURIComponent(factorId)}/activate`, { code });
export const createStepUpGrant = (payload: CreateStepUpGrantRequest) =>
  api.post<unknown, StepUpGrantView>('/account/mfa/step-up-grants', payload);
