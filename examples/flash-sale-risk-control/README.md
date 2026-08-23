# 秒杀下单风控接入示例

这个示例在创建订单和扣减库存之前调用 RiskFlow 在线决策面，并将平台动作转换成秒杀业务结果。示例拆分为两个核心组件：

- `flash-sale-risk.mjs`：Decision API 请求、超时和动作适配。
- `flash-sale-order-service.mjs`：可信上下文装载、资格校验、终态幂等、有界重试、熔断和原子下单编排。

```text
用户提交秒杀 → 装载可信价格与特征 → 资格校验 → 稳定 attemptId → RiskFlow 决策 → 动作路由 → 原子下单/扣库存
```

## 运行

要求 Node.js 20 或更高版本。先按[开发者快速接入](../../docs/guides/developer-quickstart.md)获取在线决策凭证并发布活动运行时快照。

```bash
export RISKFLOW_ONLINE_URL='http://127.0.0.1:8090'
export RISKFLOW_TENANT_ID='ten_xxx'
export RISKFLOW_WORKSPACE_ID='wsp_xxx'
export RISKFLOW_APP_ID='app_xxx'
export RISKFLOW_ENVIRONMENT_ID='env_xxx'
export RISKFLOW_RUNTIME_PROFILE_VERSION='v1'

read -r RISKFLOW_KEY_ID
read -r -s RISKFLOW_CLIENT_SECRET
export RISKFLOW_KEY_ID RISKFLOW_CLIENT_SECRET

node examples/flash-sale-risk-control/run.mjs
```

使用环境变量覆盖默认的示例特征，例如模拟机器流量：

```bash
FLASH_SALE_ATTEMPT_ID='campaign-2026-user-10086-sku-1001-submit-2' \
FLASH_SALE_IP_REQUESTS_10S=35 \
FLASH_SALE_STOCK_BOT_SCORE=96 \
node examples/flash-sale-risk-control/run.mjs
```

同一业务尝试重试时必须复用 `FLASH_SALE_ATTEMPT_ID`。完成验证码等验证后，输入已经变化，应使用新的阶段尝试 ID，例如在原 ID 后添加 `:post-verify`。

`SYSTEM_BUSY` 属于可重试结果，不会被尝试幂等层永久缓存；并发中的相同请求仍会合并成一次执行。连续失败达到阈值后本地熔断器打开，冷却期内直接返回 `LOCAL_CIRCUIT_OPEN`，不再请求 RiskFlow。

生产环境必须把示例中的 `contextProvider`、`InMemoryAttemptStore` 和 `InMemoryOrderGateway` 替换为业务服务 Adapter。商品价格、活动状态、账号画像和频率特征不得直接信任客户端输入。

## 测试

```bash
node --test examples/flash-sale-risk-control/flash-sale-risk.test.mjs
node --test examples/flash-sale-risk-control/flash-sale-order-service.test.mjs
```

完整字段、建议规则和业务处理方式见[秒杀场景接入指南](../../docs/guides/flash-sale-risk-control.md)。
