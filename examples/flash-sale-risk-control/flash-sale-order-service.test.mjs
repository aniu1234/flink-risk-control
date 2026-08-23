import assert from 'node:assert/strict';
import test from 'node:test';
import {
  ConsecutiveFailureCircuitBreaker,
  FlashSaleOrderService,
  InMemoryAttemptStore,
  InMemoryOrderGateway,
} from './flash-sale-order-service.mjs';

const command = {
  attemptId: 'campaign-1:user-1:sku-1:submit-1',
  campaignId: 'campaign-1',
  skuId: 'sku-1',
  userId: 'user-1',
  quantity: 1,
  unitPriceFen: 9900,
};

test('eligibility rejection stops before risk evaluation', async () => {
  let riskCalls = 0;
  const service = serviceWith({
    eligibility: { eligible: false, reason: 'PURCHASE_LIMIT_REACHED' },
    riskEvaluator: async () => {
      riskCalls += 1;
      return allowDecision();
    },
  });

  const result = await service.submit(command);
  assert.equal(result.status, 'NOT_ELIGIBLE');
  assert.equal(result.code, 'PURCHASE_LIMIT_REACHED');
  assert.equal(riskCalls, 0);
});

test('accepted risk decision creates an order and records decision references', async () => {
  const service = serviceWith();
  const result = await service.submit(command);

  assert.equal(result.status, 'ORDER_CREATED');
  assert.equal(result.remainingStock, 1);
  assert.equal(result.risk.decisionId, 'dec-1');
  assert.equal(result.risk.attempts, 1);
});

test('same attempt is executed once across concurrent duplicate submissions', async () => {
  let riskCalls = 0;
  const service = serviceWith({
    riskEvaluator: async () => {
      riskCalls += 1;
      return allowDecision();
    },
  });

  const [first, duplicate] = await Promise.all([service.submit(command), service.submit(command)]);
  assert.deepEqual(first, duplicate);
  assert.equal(first.status, 'ORDER_CREATED');
  assert.equal(riskCalls, 1);
});

test('terminal result remains cached for a later duplicate submission', async () => {
  let riskCalls = 0;
  const service = serviceWith({
    riskEvaluator: async () => {
      riskCalls += 1;
      return allowDecision();
    },
  });

  const first = await service.submit(command);
  const duplicate = await service.submit(command);
  assert.deepEqual(first, duplicate);
  assert.equal(riskCalls, 1);
});

test('system busy uses bounded retries with the same business attempt', async () => {
  const attemptIds = [];
  const service = serviceWith({
    riskEvaluator: async (input) => {
      attemptIds.push(input.attemptId);
      return {
        requestId: 'req-1',
        decisionId: 'dec-1',
        outcome: 'SYSTEM_BUSY',
        retryable: true,
        degraded: true,
        reason: 'CLIENT_TIMEOUT',
      };
    },
    maxRiskAttempts: 2,
  });

  const result = await service.submit(command);
  assert.equal(result.status, 'SYSTEM_BUSY');
  assert.equal(result.risk.attempts, 2);
  assert.deepEqual(attemptIds, [command.attemptId, command.attemptId]);
});

test('retryable result is released so a later client retry can execute again', async () => {
  let riskCalls = 0;
  const service = serviceWith({
    riskEvaluator: async () => {
      riskCalls += 1;
      return {
        requestId: 'req-1',
        decisionId: 'dec-1',
        outcome: 'SYSTEM_BUSY',
        retryable: true,
        degraded: true,
        reason: 'CLIENT_TIMEOUT',
      };
    },
    maxRiskAttempts: 1,
  });

  await service.submit(command);
  await service.submit(command);
  assert.equal(riskCalls, 2);
});

test('a retry can recover and then create the order', async () => {
  let riskCalls = 0;
  const service = serviceWith({
    riskEvaluator: async () => {
      riskCalls += 1;
      if (riskCalls === 1) {
        return {
          requestId: 'req-1',
          decisionId: 'dec-1',
          outcome: 'SYSTEM_BUSY',
          retryable: true,
          degraded: true,
          reason: 'HTTP_503',
        };
      }
      return allowDecision();
    },
  });

  const result = await service.submit(command);
  assert.equal(result.status, 'ORDER_CREATED');
  assert.equal(result.risk.attempts, 2);
});

test('order uniqueness also protects a different attempt from the same user', async () => {
  const service = serviceWith();
  const first = await service.submit(command);
  const second = await service.submit({ ...command, attemptId: `${command.attemptId}:retry-by-client` });

  assert.equal(first.status, 'ORDER_CREATED');
  assert.equal(second.status, 'ORDER_ALREADY_CREATED');
  assert.equal(second.orderId, first.orderId);
});

test('verification response never creates an order', async () => {
  let orderCalls = 0;
  const service = serviceWith({
    riskEvaluator: async () => ({
      requestId: 'req-1',
      decisionId: 'dec-1',
      outcome: 'VERIFY_REQUIRED',
      allowOrder: false,
      retryable: false,
      degraded: false,
      action: 'VERIFY',
      matchedRuleIds: ['flash-device-multi-user'],
    }),
    orderGateway: {
      createOrderAtomically: async () => {
        orderCalls += 1;
        return { status: 'ORDER_CREATED' };
      },
    },
  });

  const result = await service.submit(command);
  assert.equal(result.status, 'VERIFY_REQUIRED');
  assert.equal(orderCalls, 0);
});

test('trusted context overrides client supplied price before decision and ordering', async () => {
  let evaluatedPrice;
  let orderedPrice;
  const service = serviceWith({
    contextProvider: { load: async () => ({ unitPriceFen: 12800 }) },
    riskEvaluator: async (input) => {
      evaluatedPrice = input.unitPriceFen;
      return allowDecision();
    },
    orderGateway: {
      createOrderAtomically: async (input) => {
        orderedPrice = input.unitPriceFen;
        return { status: 'ORDER_CREATED', orderId: 'ord-1' };
      },
    },
  });

  await service.submit({ ...command, unitPriceFen: 1 });
  assert.equal(evaluatedPrice, 12800);
  assert.equal(orderedPrice, 12800);
});

test('circuit breaker blocks calls and recovers through one half-open probe', async () => {
  let now = 1000;
  const breaker = new ConsecutiveFailureCircuitBreaker({
    failureThreshold: 1,
    cooldownMs: 100,
    clock: () => now,
  });

  assert.equal(breaker.allowRequest(), true);
  breaker.recordFailure();
  assert.equal(breaker.snapshot().state, 'OPEN');
  assert.equal(breaker.allowRequest(), false);

  now = 1100;
  assert.equal(breaker.allowRequest(), true);
  assert.equal(breaker.snapshot().state, 'HALF_OPEN');
  assert.equal(breaker.allowRequest(), false);
  breaker.recordSuccess();
  assert.equal(breaker.snapshot().state, 'CLOSED');
  assert.equal(breaker.allowRequest(), true);
});

test('open circuit returns retryable system busy without calling RiskFlow', async () => {
  let riskCalls = 0;
  const breaker = new ConsecutiveFailureCircuitBreaker({ failureThreshold: 1, cooldownMs: 1000 });
  breaker.recordFailure();
  const service = serviceWith({
    circuitBreaker: breaker,
    riskEvaluator: async () => {
      riskCalls += 1;
      return allowDecision();
    },
  });

  const result = await service.submit(command);
  assert.equal(result.status, 'SYSTEM_BUSY');
  assert.equal(result.risk.reason, 'LOCAL_CIRCUIT_OPEN');
  assert.equal(result.risk.attempts, 0);
  assert.equal(riskCalls, 0);
});

function serviceWith({
  eligibility = { eligible: true },
  contextProvider = { load: async (input) => input },
  riskEvaluator = async () => allowDecision(),
  orderGateway = new InMemoryOrderGateway({ 'sku-1': 2 }),
  circuitBreaker,
  maxRiskAttempts = 2,
} = {}) {
  return new FlashSaleOrderService({
    riskEvaluator,
    contextProvider,
    eligibilityGateway: { check: async () => eligibility },
    orderGateway,
    attemptStore: new InMemoryAttemptStore(),
    circuitBreaker,
    maxRiskAttempts,
    retryBaseDelayMs: 0,
    sleeper: async () => {},
    random: () => 0,
  });
}

function allowDecision() {
  return {
    requestId: 'req-1',
    decisionId: 'dec-1',
    outcome: 'ACCEPTED',
    allowOrder: true,
    retryable: false,
    degraded: false,
    action: 'ALLOW',
    riskLevel: 'LOW',
    riskScore: 0,
    matchedRuleIds: [],
  };
}
