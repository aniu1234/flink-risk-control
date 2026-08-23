import assert from 'node:assert/strict';
import test from 'node:test';
import { adaptDecision, buildDecisionRequest, decisionIds } from './flash-sale-risk.mjs';

const request = { requestId: 'req-1', decisionId: 'dec-1' };

test('the same business attempt always produces the same decision IDs', () => {
  assert.deepEqual(decisionIds('campaign:user:sku:submit-1'), decisionIds('campaign:user:sku:submit-1'));
  assert.notDeepEqual(decisionIds('campaign:user:sku:submit-1'), decisionIds('campaign:user:sku:submit-2'));
});

test('ALLOW continues the order flow', () => {
  const result = adaptDecision(request, {
    decisionId: 'dec-1',
    riskLevel: 'LOW',
    riskScore: 0,
    action: 'ALLOW',
    matchedRuleIds: [],
    degraded: false,
  });
  assert.equal(result.outcome, 'ACCEPTED');
  assert.equal(result.allowOrder, true);
});

test('a degraded fail-open response is never treated as a normal allow', () => {
  const result = adaptDecision(request, {
    action: 'ALLOW',
    degraded: true,
    fallbackReason: 'FEATURES_MISSING',
  });
  assert.equal(result.outcome, 'SYSTEM_BUSY');
  assert.equal(result.allowOrder, false);
  assert.equal(result.retryable, true);
});

test('BLOCK rejects the flash-sale attempt', () => {
  const result = adaptDecision(request, {
    action: 'BLOCK',
    degraded: false,
    matchedRuleIds: ['flash-bot-score'],
  });
  assert.equal(result.outcome, 'RISK_REJECTED');
  assert.equal(result.allowOrder, false);
});

test('request contains tenant assertions and flash-sale features', () => {
  const result = buildDecisionRequest(
    {
      baseUrl: 'http://127.0.0.1:8090',
      keyId: 'key',
      clientSecret: 'secret',
      tenantId: 'ten-1',
      workspaceId: 'wsp-1',
      appId: 'app-1',
      environment: 'env-1',
      runtimeProfileVersion: 'v1',
    },
    {
      attemptId: 'attempt-1',
      userId: 'user-1',
      campaignId: 'campaign-1',
      skuId: 'sku-1',
      quantity: 1,
      unitPriceFen: 9900,
      accountAgeDays: 30,
      ordersLastMinute: 0,
      deviceAccounts24h: 1,
      ipRequests10s: 2,
      stockBotScore: 8,
      deviceIdHash: 'sha256:device',
      ipHash: 'sha256:ip',
    },
  );
  assert.equal(result.eventType, 'FLASH_SALE_ORDER');
  assert.equal(result.tenantId, 'ten-1');
  assert.equal(result.features.stockBotScore, 8);
  assert.equal(result.attributes.skuId, 'sku-1');
});
