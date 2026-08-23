import { createHash } from 'node:crypto';

const RETRYABLE_HTTP_STATUS = new Set([429, 502, 503, 504]);
const PASS_ACTIONS = new Set(['ALLOW', 'WARN']);
const REJECT_ACTIONS = new Set(['LIMIT', 'DISABLE', 'BLOCK']);

export class RiskFlowHttpError extends Error {
  constructor(status, responseBody) {
    super(`RiskFlow request failed with HTTP ${status}`);
    this.name = 'RiskFlowHttpError';
    this.status = status;
    this.responseBody = responseBody;
  }
}

export function decisionIds(attemptId) {
  requireText(attemptId, 'attemptId');
  const digest = createHash('sha256').update(attemptId).digest('hex').slice(0, 24);
  return {
    requestId: `req_flash_${digest}`,
    decisionId: `dec_flash_${digest}`,
  };
}

export function buildDecisionRequest(config, attempt) {
  validateConfig(config);
  validateAttempt(attempt);
  const ids = decisionIds(attempt.attemptId);

  return {
    ...ids,
    tenantId: config.tenantId,
    workspaceId: config.workspaceId,
    appId: config.appId,
    environment: config.environment,
    subjectId: attempt.userId,
    eventType: 'FLASH_SALE_ORDER',
    runtimeProfileVersion: config.runtimeProfileVersion,
    occurredAt: attempt.occurredAt ?? Date.now(),
    features: {
      accountAgeDays: attempt.accountAgeDays,
      ordersLastMinute: attempt.ordersLastMinute,
      deviceAccounts24h: attempt.deviceAccounts24h,
      ipRequests10s: attempt.ipRequests10s,
      stockBotScore: attempt.stockBotScore,
    },
    attributes: {
      campaignId: attempt.campaignId,
      skuId: attempt.skuId,
      quantity: attempt.quantity,
      unitPriceFen: attempt.unitPriceFen,
      channel: attempt.channel ?? 'web',
      deviceIdHash: attempt.deviceIdHash,
      ipHash: attempt.ipHash,
    },
  };
}

export async function evaluateFlashSale(config, attempt, fetchImpl = fetch) {
  const request = buildDecisionRequest(config, attempt);
  const controller = new AbortController();
  const timeout = setTimeout(() => controller.abort(), config.timeoutMs ?? 800);

  try {
    const response = await fetchImpl(`${config.baseUrl.replace(/\/$/, '')}/openapi/v1/decisions/evaluate`, {
      method: 'POST',
      signal: controller.signal,
      headers: {
        Authorization: `RiskFlowKey ${config.keyId}:${config.clientSecret}`,
        'Content-Type': 'application/json',
        'X-Request-Id': request.requestId,
      },
      body: JSON.stringify(request),
    });

    const responseBody = await readResponseBody(response);
    if (!response.ok) {
      if (RETRYABLE_HTTP_STATUS.has(response.status)) {
        return systemBusy(request, `HTTP_${response.status}`);
      }
      throw new RiskFlowHttpError(response.status, responseBody);
    }
    return adaptDecision(request, responseBody);
  } catch (error) {
    if (error instanceof RiskFlowHttpError) throw error;
    const reason = error?.name === 'AbortError' ? 'CLIENT_TIMEOUT' : 'NETWORK_ERROR';
    return systemBusy(request, reason);
  } finally {
    clearTimeout(timeout);
  }
}

export function adaptDecision(request, decision) {
  if (decision.degraded === true) {
    return systemBusy(request, decision.fallbackReason ?? 'RISKFLOW_DEGRADED', decision);
  }

  const base = {
    requestId: request.requestId,
    decisionId: decision.decisionId ?? request.decisionId,
    riskLevel: decision.riskLevel ?? 'UNKNOWN',
    riskScore: decision.riskScore ?? null,
    action: decision.action ?? 'UNKNOWN',
    matchedRuleIds: decision.matchedRuleIds ?? [],
    degraded: false,
  };

  if (PASS_ACTIONS.has(base.action)) {
    return { ...base, outcome: 'ACCEPTED', allowOrder: true, retryable: false };
  }
  if (base.action === 'VERIFY') {
    return { ...base, outcome: 'VERIFY_REQUIRED', allowOrder: false, retryable: false };
  }
  if (base.action === 'REVIEW') {
    return { ...base, outcome: 'PENDING_REVIEW', allowOrder: false, retryable: false };
  }
  if (REJECT_ACTIONS.has(base.action)) {
    return { ...base, outcome: 'RISK_REJECTED', allowOrder: false, retryable: false };
  }
  return systemBusy(request, 'UNKNOWN_ACTION', decision);
}

function systemBusy(request, reason, decision = {}) {
  return {
    requestId: request.requestId,
    decisionId: decision.decisionId ?? request.decisionId,
    outcome: 'SYSTEM_BUSY',
    allowOrder: false,
    retryable: true,
    degraded: true,
    reason,
    action: decision.action ?? null,
    matchedRuleIds: decision.matchedRuleIds ?? [],
  };
}

async function readResponseBody(response) {
  const contentType = response.headers.get('content-type') ?? '';
  return contentType.includes('application/json') ? response.json() : response.text();
}

function validateConfig(config) {
  requireText(config.baseUrl, 'baseUrl');
  requireText(config.keyId, 'keyId');
  requireText(config.clientSecret, 'clientSecret');
  requireText(config.tenantId, 'tenantId');
  requireText(config.workspaceId, 'workspaceId');
  requireText(config.appId, 'appId');
  requireText(config.environment, 'environment');
  requireText(config.runtimeProfileVersion, 'runtimeProfileVersion');
}

function validateAttempt(attempt) {
  requireText(attempt.attemptId, 'attemptId');
  requireText(attempt.userId, 'userId');
  requireText(attempt.campaignId, 'campaignId');
  requireText(attempt.skuId, 'skuId');
  requireText(attempt.deviceIdHash, 'deviceIdHash');
  requireText(attempt.ipHash, 'ipHash');
  for (const field of [
    'quantity',
    'unitPriceFen',
    'accountAgeDays',
    'ordersLastMinute',
    'deviceAccounts24h',
    'ipRequests10s',
    'stockBotScore',
  ]) {
    if (!Number.isFinite(attempt[field])) throw new TypeError(`${field} must be a finite number`);
  }
}

function requireText(value, field) {
  if (typeof value !== 'string' || value.trim() === '') {
    throw new TypeError(`${field} must be a non-empty string`);
  }
}
