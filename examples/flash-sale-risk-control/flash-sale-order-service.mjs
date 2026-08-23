import { createHash } from 'node:crypto';
import { decisionIds } from './flash-sale-risk.mjs';

export class FlashSaleOrderService {
  constructor({
    riskEvaluator,
    contextProvider,
    eligibilityGateway,
    orderGateway,
    attemptStore,
    circuitBreaker = new NoopCircuitBreaker(),
    idempotencyNamespace = 'flash-sale',
    maxRiskAttempts = 2,
    retryBaseDelayMs = 25,
    sleeper = (delayMs) => new Promise((resolve) => setTimeout(resolve, delayMs)),
    random = Math.random,
  }) {
    requireFunction(riskEvaluator, 'riskEvaluator');
    requireMethod(contextProvider, 'load', 'contextProvider');
    requireMethod(eligibilityGateway, 'check', 'eligibilityGateway');
    requireMethod(orderGateway, 'createOrderAtomically', 'orderGateway');
    requireMethod(attemptStore, 'executeOnce', 'attemptStore');
    requireMethod(circuitBreaker, 'allowRequest', 'circuitBreaker');
    requireMethod(circuitBreaker, 'recordSuccess', 'circuitBreaker');
    requireMethod(circuitBreaker, 'recordFailure', 'circuitBreaker');
    requireText(idempotencyNamespace, 'idempotencyNamespace');
    if (!Number.isInteger(maxRiskAttempts) || maxRiskAttempts < 1 || maxRiskAttempts > 3) {
      throw new TypeError('maxRiskAttempts must be an integer between 1 and 3');
    }
    if (!Number.isFinite(retryBaseDelayMs) || retryBaseDelayMs < 0) {
      throw new TypeError('retryBaseDelayMs must be a non-negative number');
    }
    requireFunction(sleeper, 'sleeper');
    requireFunction(random, 'random');

    this.riskEvaluator = riskEvaluator;
    this.contextProvider = contextProvider;
    this.eligibilityGateway = eligibilityGateway;
    this.orderGateway = orderGateway;
    this.attemptStore = attemptStore;
    this.circuitBreaker = circuitBreaker;
    this.idempotencyNamespace = idempotencyNamespace;
    this.maxRiskAttempts = maxRiskAttempts;
    this.retryBaseDelayMs = retryBaseDelayMs;
    this.sleeper = sleeper;
    this.random = random;
  }

  async submit(command) {
    validateCommand(command);
    const key = [this.idempotencyNamespace, command.campaignId, command.skuId, command.userId, command.attemptId].join(
      ':',
    );
    return this.attemptStore.executeOnce(key, () => this.#submitOnce(command));
  }

  async #submitOnce(command) {
    const trustedContext = await this.contextProvider.load(command);
    const attempt = mergeTrustedContext(command, trustedContext);
    validateTrustedContext(attempt);

    const eligibility = await this.eligibilityGateway.check(attempt);
    if (!eligibility?.eligible) {
      return {
        status: 'NOT_ELIGIBLE',
        code: eligibility?.reason ?? 'ELIGIBILITY_REJECTED',
        retryable: false,
      };
    }

    const { risk, attempts } = await this.#evaluateRisk(attempt);
    const riskSummary = summarizeRisk(risk, attempts);

    if (risk.outcome === 'ACCEPTED' && risk.allowOrder === true) {
      const order = await this.orderGateway.createOrderAtomically({
        attemptId: attempt.attemptId,
        campaignId: attempt.campaignId,
        skuId: attempt.skuId,
        userId: attempt.userId,
        quantity: attempt.quantity,
        unitPriceFen: attempt.unitPriceFen,
        requestId: risk.requestId,
        decisionId: risk.decisionId,
      });
      return { ...order, retryable: false, risk: riskSummary };
    }

    return {
      status: risk.outcome,
      retryable: risk.retryable === true,
      risk: riskSummary,
    };
  }

  async #evaluateRisk(command) {
    let risk;
    let calls = 0;
    for (let attempt = 1; attempt <= this.maxRiskAttempts; attempt += 1) {
      if (!this.circuitBreaker.allowRequest()) {
        return { risk: circuitOpen(command), attempts: calls };
      }
      calls += 1;
      try {
        risk = await this.riskEvaluator(command);
      } catch (error) {
        this.circuitBreaker.recordSuccess();
        throw error;
      }
      if (risk.outcome !== 'SYSTEM_BUSY' || risk.retryable !== true) {
        this.circuitBreaker.recordSuccess();
        return { risk, attempts: calls };
      }
      this.circuitBreaker.recordFailure();
      if (attempt < this.maxRiskAttempts) {
        await this.sleeper(retryDelay(this.retryBaseDelayMs, attempt, this.random));
      }
    }
    return { risk, attempts: calls };
  }
}

export class InMemoryAttemptStore {
  constructor() {
    this.operations = new Map();
  }

  executeOnce(attemptId, operation) {
    const existing = this.operations.get(attemptId);
    if (existing) return existing;

    const current = Promise.resolve().then(operation);
    this.operations.set(attemptId, current);
    current.then(
      (result) => {
        if (result?.retryable === true && this.operations.get(attemptId) === current) {
          this.operations.delete(attemptId);
        }
      },
      () => {
        if (this.operations.get(attemptId) === current) this.operations.delete(attemptId);
      },
    );
    return current;
  }
}

export class ConsecutiveFailureCircuitBreaker {
  constructor({ failureThreshold = 5, cooldownMs = 1000, clock = Date.now } = {}) {
    if (!Number.isInteger(failureThreshold) || failureThreshold < 1) {
      throw new TypeError('failureThreshold must be a positive integer');
    }
    if (!Number.isFinite(cooldownMs) || cooldownMs < 1) {
      throw new TypeError('cooldownMs must be a positive number');
    }
    requireFunction(clock, 'clock');
    this.failureThreshold = failureThreshold;
    this.cooldownMs = cooldownMs;
    this.clock = clock;
    this.failures = 0;
    this.state = 'CLOSED';
    this.openUntil = 0;
  }

  allowRequest() {
    if (this.state === 'CLOSED') return true;
    if (this.state === 'HALF_OPEN') return false;
    if (this.clock() < this.openUntil) return false;
    this.state = 'HALF_OPEN';
    return true;
  }

  recordSuccess() {
    this.failures = 0;
    this.state = 'CLOSED';
    this.openUntil = 0;
  }

  recordFailure() {
    this.failures += 1;
    if (this.state === 'HALF_OPEN' || this.failures >= this.failureThreshold) {
      this.state = 'OPEN';
      this.openUntil = this.clock() + this.cooldownMs;
    }
  }

  snapshot() {
    return { state: this.state, failures: this.failures, openUntil: this.openUntil };
  }
}

class NoopCircuitBreaker {
  allowRequest() {
    return true;
  }

  recordSuccess() {}

  recordFailure() {}
}

export class InMemoryOrderGateway {
  constructor(initialStockBySku = {}) {
    this.stockBySku = new Map(Object.entries(initialStockBySku));
    this.ordersByPurchaseKey = new Map();
  }

  async createOrderAtomically(command) {
    const purchaseKey = `${command.campaignId}:${command.skuId}:${command.userId}`;
    const existing = this.ordersByPurchaseKey.get(purchaseKey);
    if (existing) return { ...existing, status: 'ORDER_ALREADY_CREATED' };

    const stock = this.stockBySku.get(command.skuId) ?? 0;
    if (stock < command.quantity) return { status: 'SOLD_OUT' };

    this.stockBySku.set(command.skuId, stock - command.quantity);
    const order = {
      status: 'ORDER_CREATED',
      orderId: orderId(command.attemptId),
      remainingStock: stock - command.quantity,
    };
    this.ordersByPurchaseKey.set(purchaseKey, order);
    return order;
  }
}

function summarizeRisk(risk, attempts) {
  return {
    requestId: risk.requestId,
    decisionId: risk.decisionId,
    action: risk.action ?? null,
    riskLevel: risk.riskLevel ?? null,
    riskScore: risk.riskScore ?? null,
    matchedRuleIds: risk.matchedRuleIds ?? [],
    degraded: risk.degraded === true,
    reason: risk.reason ?? null,
    attempts,
  };
}

function mergeTrustedContext(command, trustedContext) {
  if (trustedContext === null || typeof trustedContext !== 'object') {
    throw new TypeError('contextProvider.load must return an object');
  }
  return {
    ...command,
    ...trustedContext,
    attemptId: command.attemptId,
    campaignId: command.campaignId,
    skuId: command.skuId,
    userId: command.userId,
    quantity: command.quantity,
    channel: command.channel,
    deviceIdHash: command.deviceIdHash,
    ipHash: command.ipHash,
  };
}

function circuitOpen(command) {
  const ids = decisionIds(command.attemptId);
  return {
    ...ids,
    outcome: 'SYSTEM_BUSY',
    allowOrder: false,
    retryable: true,
    degraded: true,
    reason: 'LOCAL_CIRCUIT_OPEN',
    action: null,
    matchedRuleIds: [],
  };
}

function retryDelay(baseDelayMs, attempt, random) {
  const exponential = baseDelayMs * 2 ** (attempt - 1);
  const jitter = Math.floor(random() * Math.max(baseDelayMs, 1));
  return exponential + jitter;
}

function orderId(attemptId) {
  return `ord_flash_${createHash('sha256').update(attemptId).digest('hex').slice(0, 20)}`;
}

function validateCommand(command) {
  for (const field of ['attemptId', 'campaignId', 'skuId', 'userId']) {
    if (typeof command[field] !== 'string' || command[field].trim() === '') {
      throw new TypeError(`${field} must be a non-empty string`);
    }
  }
  if (!Number.isInteger(command.quantity) || command.quantity < 1) {
    throw new TypeError('quantity must be a positive integer');
  }
}

function validateTrustedContext(context) {
  if (!Number.isInteger(context.unitPriceFen) || context.unitPriceFen < 0) {
    throw new TypeError('unitPriceFen must be a non-negative integer');
  }
}

function requireText(value, name) {
  if (typeof value !== 'string' || value.trim() === '') {
    throw new TypeError(`${name} must be a non-empty string`);
  }
}

function requireFunction(value, name) {
  if (typeof value !== 'function') throw new TypeError(`${name} must be a function`);
}

function requireMethod(value, method, name) {
  if (typeof value?.[method] !== 'function') throw new TypeError(`${name}.${method} must be a function`);
}
