import { controlApi as api } from './http';
import type { Scope } from '@/types/control';
export interface AccessStatus {
  connectionState: string;
  lastEventAt?: string;
  lastEventType?: string;
  events24h: number;
  schemaErrors24h: number;
  errorRate24h: number;
  averageIngestLatencyMs: number;
  managedChannelStatus: string;
  activeWebhooks: number;
  failedDeliveries24h: number;
  readyConnectors: number;
}
export interface ManagedChannel {
  resourceRouteId: string;
  mode: string;
  status: string;
  isolationLevel: string;
  routingNamespace: string;
  maxQps: number;
  ingressTopic: string;
  decisionFactTopic: string;
  dlqTopic: string;
  redisNamespace: string;
}
export interface EventReceipt {
  eventId: string;
  validationStatus: string;
  validationErrors: Array<{ code: string; field: string; message: string }>;
  duplicate: boolean;
  receivedAt: number;
}
export interface WebhookView {
  webhookId: string;
  endpointName: string;
  callbackUrl: string;
  eventTypes: string[];
  signatureAlgorithm: string;
  timeoutMs: number;
  maxRetries: number;
  critical: boolean;
  status: string;
  createdAt: string;
}
export interface DeliveryView {
  deliveryId: string;
  webhookId: string;
  eventType: string;
  retryCount: number;
  maxRetryCount: number;
  responseStatusCode?: number;
  deliveryStatus: string;
  nextAction: string;
  createdAt: string;
}
export interface ConnectorView {
  connectorId: string;
  connectorName: string;
  connectorType: string;
  direction: string;
  config: Record<string, unknown>;
  secretRef: string;
  status: string;
  lastValidationStatus: string;
  lastErrorMessage?: string;
  createdAt: string;
}
const base = (s: Scope) =>
  `/tenants/${encodeURIComponent(s.tenantId)}/workspaces/${encodeURIComponent(s.workspaceId)}/applications/${encodeURIComponent(s.appId)}/environments/${encodeURIComponent(s.environmentId)}/integrations`;
export const getIntegrationStatus = (s: Scope) => api.get<unknown, AccessStatus>(`${base(s)}/status`);
export const getManagedChannel = (s: Scope) => api.get<unknown, ManagedChannel>(`${base(s)}/managed-channel`);
export const debugEvent = (s: Scope, p: Record<string, unknown>) =>
  api.post<unknown, EventReceipt>(`${base(s)}/debug-events`, p);
export const listWebhooks = (s: Scope) => api.get<unknown, WebhookView[]>(`${base(s)}/webhooks`);
export const createWebhook = (s: Scope, p: Record<string, unknown>) =>
  api.post<unknown, WebhookView>(`${base(s)}/webhooks`, p);
export const webhookAction = (s: Scope, id: string, a: string) =>
  api.post(`${base(s)}/webhooks/${encodeURIComponent(id)}/actions/${a}`);
export const listDeliveries = (s: Scope) => api.get<unknown, DeliveryView[]>(`${base(s)}/webhook-deliveries`);
export const retryDelivery = (s: Scope, id: string) =>
  api.post(`${base(s)}/webhook-deliveries/${encodeURIComponent(id)}/retry`);
export const listConnectors = (s: Scope) => api.get<unknown, ConnectorView[]>(`${base(s)}/connectors`);
export const createConnector = (s: Scope, p: Record<string, unknown>) => api.post(`${base(s)}/connectors`, p);
export const validateConnector = (s: Scope, id: string) =>
  api.post<unknown, { message: string }>(`${base(s)}/connectors/${encodeURIComponent(id)}/validate`);
