# 秒杀场景接入风控

## 1. 接入目标

秒杀流量具有请求集中、库存有限、机器流量高和重复提交多的特点。风控调用应位于业务资格校验之后、创建订单和扣减库存之前：

```text
登录与活动资格校验
  → 生成稳定的业务尝试 ID
  → 调用 RiskFlow 在线决策
  → 映射业务动作
  → 原子创建订单与扣减库存
```

仓库提供了无第三方依赖的 Node.js 示例：[flash-sale-risk-control](../../examples/flash-sale-risk-control/README.md)。

核心代码分为两个边界：

- `flash-sale-risk.mjs` 只负责 RiskFlow 协议、认证、超时和动作适配。
- `flash-sale-order-service.mjs` 负责编排可信上下文装载、资格校验、业务尝试幂等、有界重试、熔断和订单网关。

## 2. 请求模型

调用在线决策端点：

```text
POST /openapi/v1/decisions/evaluate
Authorization: RiskFlowKey <keyId>:<clientSecret>
```

示例使用 `eventType=FLASH_SALE_ORDER`，并发送以下场景字段：

| 字段                | 区域         | 含义                         |
| ------------------- | ------------ | ---------------------------- |
| `accountAgeDays`    | `features`   | 账号注册天数                 |
| `ordersLastMinute`  | `features`   | 用户最近一分钟下单次数       |
| `deviceAccounts24h` | `features`   | 设备最近 24 小时关联账号数   |
| `ipRequests10s`     | `features`   | IP 最近 10 秒请求次数        |
| `stockBotScore`     | `features`   | 机器抢购评分，建议范围 0–100 |
| `campaignId`        | `attributes` | 秒杀活动 ID                  |
| `skuId`             | `attributes` | 商品 SKU                     |
| `quantity`          | `attributes` | 购买数量                     |
| `unitPriceFen`      | `attributes` | 商品单价，单位分             |
| `deviceIdHash`      | `attributes` | 设备标识哈希                 |
| `ipHash`            | `attributes` | IP 哈希                      |

不要发送原始设备指纹、完整 IP、手机号或其他敏感信息。可信租户作用域来自应用凭证，请求体中的 `tenantId / workspaceId / appId / environment` 只用于一致性校验。

### 2.1 可信输入边界

客户端只应提交购买意图和非敏感标识。服务端通过 `contextProvider` 从商品、账户画像和频控 Adapter 装载可信字段：

| 来源           | 字段                                                  | 信任策略                           |
| -------------- | ----------------------------------------------------- | ---------------------------------- |
| 客户端请求     | `attemptId / campaignId / skuId / quantity / channel` | 校验格式，不信任价格或风险结论     |
| 商品与活动服务 | `unitPriceFen / 活动状态 / 限购配置`                  | 服务端权威                         |
| 账户画像服务   | `accountAgeDays / deviceAccounts24h`                  | 服务端权威                         |
| 频控与模型服务 | `ordersLastMinute / ipRequests10s / stockBotScore`    | 服务端权威，并记录特征版本         |
| 接入层         | `deviceIdHash / ipHash`                               | 在进入业务日志和 RiskFlow 前哈希化 |

示例会用可信上下文覆盖客户端伪造的 `unitPriceFen`。生产实现还应为上下文 Adapter 配置独立超时、缓存新鲜度和失败策略。

## 3. 建议规则

以下表达式可作为首版规则基线，阈值需要根据活动压测和历史分布调整：

| 规则 ID                    | Aviator 表达式                                | 风险等级 | 动作   |
| -------------------------- | --------------------------------------------- | -------- | ------ |
| `flash-quantity-limit`     | `quantity > 1`                                | HIGH     | LIMIT  |
| `flash-ip-burst`           | `ipRequests10s >= 20`                         | HIGH     | LIMIT  |
| `flash-device-multi-user`  | `deviceAccounts24h >= 5`                      | HIGH     | VERIFY |
| `flash-new-account-burst`  | `accountAgeDays < 1 && ordersLastMinute >= 3` | HIGH     | REVIEW |
| `flash-bot-score-critical` | `stockBotScore >= 90`                         | CRITICAL | BLOCK  |

规则动作必须使用平台权威字典 `ALLOW / WARN / VERIFY / REVIEW / LIMIT / DISABLE / BLOCK`。场景接入层再将这些动作映射为业务结果，不要在规则中新增 `REJECT`、`HOLD` 等同义动作。

## 4. 业务动作映射

| RiskFlow 结果              | 秒杀业务结果      | 处理方式                                     |
| -------------------------- | ----------------- | -------------------------------------------- |
| `ALLOW / WARN`             | `ACCEPTED`        | 进入原子下单与扣库存流程                     |
| `VERIFY`                   | `VERIFY_REQUIRED` | 完成人机验证后，使用新的阶段尝试 ID 再次决策 |
| `REVIEW`                   | `PENDING_REVIEW`  | 不锁库存；进入异步审核或返回活动繁忙         |
| `LIMIT / DISABLE / BLOCK`  | `RISK_REJECTED`   | 不创建订单，返回统一风险结果                 |
| `degraded=true` 或调用超时 | `SYSTEM_BUSY`     | 不锁库存；复用原尝试 ID 做有界重试           |

秒杀属于库存和资金敏感场景。示例即使收到降级策略产生的 `ALLOW`，只要 `degraded=true`，也不会把它当作正常放行。是否采用其他策略必须由业务方和风险负责人共同确认。

## 5. 幂等与顺序

1. 客户端提交时由服务端生成或接收稳定的 `attemptId`。
2. 示例对 `attemptId` 做 SHA-256 摘要，派生固定的 `requestId` 和 `decisionId`。
3. 网络超时、`429`、`502`、`503`、`504` 重试时复用原 `attemptId`。
4. 业务订单表仍需建立活动、用户、SKU 维度的唯一约束；风控幂等不能替代下单幂等。
5. 只有 `ACCEPTED` 才允许进入库存事务。风控调用期间不要提前占用库存。

完成验证码、设备验证等操作后，请求特征已经变化。此时应使用新的阶段尝试 ID（例如 `<attemptId>:post-verify`），否则 RiskFlow 会返回原决策的幂等结果。

### 5.1 两层幂等

示例刻意保留两层不同的幂等边界：

| 层级     | 幂等键                                       | 解决的问题                       |
| -------- | -------------------------------------------- | -------------------------------- |
| 风控决策 | 由 `attemptId` 派生的 `requestId/decisionId` | 超时重试不产生重复决策事实       |
| 秒杀订单 | `campaignId + skuId + userId`                | 重复点击或不同尝试不产生重复订单 |

`InMemoryAttemptStore` 和 `InMemoryOrderGateway` 只用于本地演示。生产实现应分别替换为带唯一约束的持久化幂等记录，以及具备数据库事务、Redis Lua 或库存服务原子接口的订单 Adapter。

尝试幂等采用“并发合并、仅终态缓存”：同一时刻的重复提交共享一个执行结果；`ORDER_CREATED`、风险拒绝等终态会被缓存；`SYSTEM_BUSY` 和执行异常会释放占位，使客户端之后能够复用相同 `attemptId` 真正重试。

### 5.2 有界重试

下单编排器默认最多调用 RiskFlow 两次，重试使用相同的业务尝试 ID，并采用指数退避加抖动。最大次数限制为 3，避免秒杀流量放大依赖故障。只有 `SYSTEM_BUSY + retryable=true` 可以自动重试；风险拒绝、验证和审核结果均不可自动重试。

### 5.3 本地熔断

示例提供连续失败熔断器：

1. `CLOSED` 状态正常请求 RiskFlow。
2. 可恢复失败达到阈值后进入 `OPEN`，直接返回 `SYSTEM_BUSY / LOCAL_CIRCUIT_OPEN`。
3. 冷却时间结束后进入 `HALF_OPEN`，仅允许一个探测请求。
4. 探测成功回到 `CLOSED`；失败重新进入 `OPEN`。

认证、权限或请求契约错误会抛给接入方修复，不应通过自动重试或熔断掩盖。

## 6. 核心状态

| 状态                    | 是否扣库存 | 是否可自动重试 | 说明                         |
| ----------------------- | ---------- | -------------- | ---------------------------- |
| `NOT_ELIGIBLE`          | 否         | 否             | 活动资格或业务限购未通过     |
| `VERIFY_REQUIRED`       | 否         | 否             | 完成验证后以新阶段重新决策   |
| `PENDING_REVIEW`        | 否         | 否             | 进入异步审核，不占用秒杀库存 |
| `RISK_REJECTED`         | 否         | 否             | 命中限制或阻断规则           |
| `SYSTEM_BUSY`           | 否         | 是             | 风控依赖异常或调用超时       |
| `SOLD_OUT`              | 否         | 否             | 风控放行，但库存已耗尽       |
| `ORDER_CREATED`         | 是         | 否             | 订单和库存处理成功           |
| `ORDER_ALREADY_CREATED` | 已处理     | 否             | 订单业务幂等命中             |

## 7. 超时、错误与可观测性

- 示例客户端超时预算默认为 800ms，可通过 `RISKFLOW_TIMEOUT_MS` 调整，但必须小于秒杀业务总超时预算。
- `400` 是请求契约错误；`401/403` 是凭证或作用域错误，属于接入问题，不应自动重试。
- 可恢复网络错误和限流只做带抖动的有界重试，禁止无上限重试。
- 日志记录 `requestId`、`decisionId`、`campaignId`、`skuId` 和 `matchedRuleIds`，不得记录 Secret 或原始敏感字段。
- 对 `SYSTEM_BUSY`、`VERIFY_REQUIRED`、`RISK_REJECTED` 分别统计比例、延迟和转化，避免只观察 HTTP 成功率。

## 8. 本地验证

正常请求：

```bash
node examples/flash-sale-risk-control/run.mjs
```

模拟高风险机器流量：

```bash
FLASH_SALE_ATTEMPT_ID='campaign-2026-user-10086-sku-1001-submit-2' \
FLASH_SALE_IP_REQUESTS_10S=35 \
FLASH_SALE_STOCK_BOT_SCORE=96 \
node examples/flash-sale-risk-control/run.mjs
```

运行不依赖在线服务的单元测试：

```bash
node --test examples/flash-sale-risk-control/flash-sale-risk.test.mjs
node --test examples/flash-sale-risk-control/flash-sale-order-service.test.mjs
```
