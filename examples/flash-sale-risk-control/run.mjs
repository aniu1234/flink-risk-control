import { evaluateFlashSale, RiskFlowHttpError } from './flash-sale-risk.mjs';
import {
  ConsecutiveFailureCircuitBreaker,
  FlashSaleOrderService,
  InMemoryAttemptStore,
  InMemoryOrderGateway,
} from './flash-sale-order-service.mjs';

const config = {
  baseUrl: requiredEnv('RISKFLOW_ONLINE_URL'),
  keyId: requiredEnv('RISKFLOW_KEY_ID'),
  clientSecret: requiredEnv('RISKFLOW_CLIENT_SECRET'),
  tenantId: requiredEnv('RISKFLOW_TENANT_ID'),
  workspaceId: requiredEnv('RISKFLOW_WORKSPACE_ID'),
  appId: requiredEnv('RISKFLOW_APP_ID'),
  environment: requiredEnv('RISKFLOW_ENVIRONMENT_ID'),
  runtimeProfileVersion: process.env.RISKFLOW_RUNTIME_PROFILE_VERSION ?? 'v1',
  timeoutMs: numberEnv('RISKFLOW_TIMEOUT_MS', 800),
};

const attempt = {
  attemptId: process.env.FLASH_SALE_ATTEMPT_ID ?? 'campaign-2026-user-10086-sku-1001-submit-1',
  userId: process.env.FLASH_SALE_USER_ID ?? 'user-10086',
  campaignId: process.env.FLASH_SALE_CAMPAIGN_ID ?? 'campaign-2026',
  skuId: process.env.FLASH_SALE_SKU_ID ?? 'sku-1001',
  quantity: numberEnv('FLASH_SALE_QUANTITY', 1),
  channel: process.env.FLASH_SALE_CHANNEL ?? 'web',
  deviceIdHash: process.env.FLASH_SALE_DEVICE_ID_HASH ?? 'sha256:device-demo',
  ipHash: process.env.FLASH_SALE_IP_HASH ?? 'sha256:ip-demo',
};

const trustedContext = {
  unitPriceFen: numberEnv('FLASH_SALE_UNIT_PRICE_FEN', 9900),
  accountAgeDays: numberEnv('FLASH_SALE_ACCOUNT_AGE_DAYS', 30),
  ordersLastMinute: numberEnv('FLASH_SALE_ORDERS_LAST_MINUTE', 0),
  deviceAccounts24h: numberEnv('FLASH_SALE_DEVICE_ACCOUNTS_24H', 1),
  ipRequests10s: numberEnv('FLASH_SALE_IP_REQUESTS_10S', 2),
  stockBotScore: numberEnv('FLASH_SALE_STOCK_BOT_SCORE', 8),
};

try {
  const orderService = new FlashSaleOrderService({
    riskEvaluator: (command) => evaluateFlashSale(config, command),
    contextProvider: {
      load: async () => trustedContext,
    },
    eligibilityGateway: {
      check: async () => ({
        eligible: process.env.FLASH_SALE_ELIGIBLE !== 'false',
        reason: 'ACTIVITY_OR_PURCHASE_LIMIT_REJECTED',
      }),
    },
    orderGateway: new InMemoryOrderGateway({
      [attempt.skuId]: numberEnv('FLASH_SALE_INITIAL_STOCK', 10),
    }),
    attemptStore: new InMemoryAttemptStore(),
    circuitBreaker: new ConsecutiveFailureCircuitBreaker({
      failureThreshold: numberEnv('RISKFLOW_CIRCUIT_FAILURE_THRESHOLD', 4),
      cooldownMs: numberEnv('RISKFLOW_CIRCUIT_COOLDOWN_MS', 1000),
    }),
    idempotencyNamespace: `${config.tenantId}:${config.appId}:${config.environment}`,
    maxRiskAttempts: numberEnv('RISKFLOW_MAX_ATTEMPTS', 2),
  });
  const result = await orderService.submit(attempt);
  console.log(JSON.stringify(result, null, 2));

  if (result.status === 'ORDER_CREATED' || result.status === 'ORDER_ALREADY_CREATED') {
    console.log('业务动作：订单已创建，库存已在同一原子边界内扣减。');
  } else if (result.status === 'VERIFY_REQUIRED') {
    console.log('业务动作：完成验证后使用新的阶段尝试 ID 重新决策。');
  } else if (result.retryable) {
    console.log('业务动作：不锁库存；复用当前尝试 ID 做有界重试。');
  } else {
    console.log('业务动作：不创建订单，并向用户返回统一业务结果。');
  }
} catch (error) {
  if (error instanceof RiskFlowHttpError) {
    console.error(`接入或凭证错误：HTTP ${error.status}`);
  } else {
    console.error(error instanceof Error ? error.message : String(error));
  }
  process.exitCode = 1;
}

function requiredEnv(name) {
  const value = process.env[name];
  if (!value) throw new Error(`missing required environment variable: ${name}`);
  return value;
}

function numberEnv(name, fallback) {
  const raw = process.env[name];
  if (raw === undefined) return fallback;
  const value = Number(raw);
  if (!Number.isFinite(value)) throw new Error(`${name} must be a finite number`);
  return value;
}
