import { controlApi as api } from './http';
import type { components } from './generated/control';

export type TenantResourceTreeView = components['schemas']['TenantResourceTreeView'];
export type WorkspaceNode = components['schemas']['WorkspaceNode'];
export type ApplicationNode = components['schemas']['ApplicationNode'];
export type CreateWorkspaceRequest = components['schemas']['CreateWorkspaceRequest'];
export type CreateApplicationRequest = components['schemas']['CreateApplicationRequest'];
export type CreateEnvironmentRequest = components['schemas']['CreateEnvironmentRequest'];
export type CreateTenantLifecycleRequest = components['schemas']['CreateTenantLifecycleRequest'];
export type TenantLifecycleTaskView = components['schemas']['TenantLifecycleTaskView'];

const tenantPath = (tenantId: string) => `/tenants/${encodeURIComponent(tenantId)}`;

export const getTenantResourceTree = (tenantId: string, signal?: AbortSignal) =>
  api.get<unknown, TenantResourceTreeView>(`${tenantPath(tenantId)}/resource-tree`, { signal });
export const createWorkspace = (tenantId: string, payload: CreateWorkspaceRequest) =>
  api.post(`${tenantPath(tenantId)}/workspaces`, payload);
export const createApplication = (tenantId: string, workspaceId: string, payload: CreateApplicationRequest) =>
  api.post(`${tenantPath(tenantId)}/workspaces/${encodeURIComponent(workspaceId)}/applications`, payload);
export const createEnvironment = (
  tenantId: string,
  workspaceId: string,
  appId: string,
  payload: CreateEnvironmentRequest,
) =>
  api.post(
    `${tenantPath(tenantId)}/workspaces/${encodeURIComponent(workspaceId)}` +
      `/applications/${encodeURIComponent(appId)}/environments`,
    payload,
  );
export const getTenantLifecycleTasks = (tenantId: string, signal?: AbortSignal) =>
  api.get<unknown, TenantLifecycleTaskView[]>(`${tenantPath(tenantId)}/lifecycle-tasks`, { signal });
export const createTenantLifecycleTask = (
  tenantId: string,
  payload: CreateTenantLifecycleRequest,
  stepUpToken: string,
) =>
  api.post<unknown, TenantLifecycleTaskView>(`${tenantPath(tenantId)}/lifecycle-tasks`, payload, {
    headers: { 'X-RiskFlow-Step-Up': stepUpToken },
  });
