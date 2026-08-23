# 典型风控案例与页面接入说明

## 1. 文档定位

本文提供四套可直接用于方案评审、Sandbox 调试和业务接入的风险场景模板：

| 场景           | 风控时点                   | 推荐模式                | 主要动作                          |
| -------------- | -------------------------- | ----------------------- | --------------------------------- |
| 异常登录与撞库 | 密码校验通过后、签发会话前 | 同步决策 + 登录结果事件 | `ALLOW / VERIFY / REVIEW / BLOCK` |
| 秒杀与机器抢购 | 创建订单和扣减库存前       | 同步决策 + 下单事实事件 | `ALLOW / VERIFY / LIMIT / BLOCK`  |
| 优惠券薅羊毛   | 领券资格通过后、发券前     | 同步决策 + 领用结果事件 | `ALLOW / VERIFY / REVIEW / BLOCK` |
| 支付与提现     | 创建资金指令和出款前       | 同步决策 + 资金结果回传 | `ALLOW / VERIFY / REVIEW / BLOCK` |

开发者中心的“场景案例”页签已提供相同模板，并可将事件 JSON 直接载入在线事件调试器。模板阈值是方案基线，不代表策略已经发布；生产阈值必须通过本租户历史分布、回放和误杀率验收确定。

## 2. 页面接入总原则

### 2.1 调用边界

浏览器、小程序和移动 App 不得直接调用 RiskFlow，也不得持有 `keyId`、`clientSecret` 或 Webhook 签名密钥。正确链路是：

```text
业务页面
  → 业务 API / BFF
  → 账户、设备、IP、频控、订单等可信 Adapter
  → RiskFlow Decision API
  → 业务动作映射
  → 页面展示放行、验证、审核、限流或拒绝
  → 业务完成后回传结果事件
```

页面只提交业务意图，例如 `attemptId`、活动 ID、商品 ID、数量或提现申请 ID。金额、账户状态、历史频次、设备关联数和风险评分必须由服务端权威数据源装载，不能相信客户端声明。

### 2.2 同步决策请求

服务端调用：

```text
POST /openapi/v1/decisions/evaluate
Authorization: RiskFlowKey <keyId>:<clientSecret>
```

通用请求结构：

```json
{
  "requestId": "req_<stable-attempt-id>",
  "decisionId": "dec_<stable-attempt-id>",
  "tenantId": "ten_xxx",
  "workspaceId": "wks_xxx",
  "appId": "app_xxx",
  "environment": "env_xxx",
  "subjectId": "user_hash_xxx",
  "eventType": "LOGIN",
  "runtimeProfileVersion": "v1",
  "occurredAt": 1787472000000,
  "features": {
    "ipRiskScore": 88
  },
  "attributes": {
    "channel": "web"
  }
}
```

`tenantId / workspaceId / appId / environment` 是一致性声明，可信作用域以服务端凭证解析结果为准。网络超时重试必须复用相同 `requestId` 和 `decisionId`。

### 2.3 页面动作映射

| RiskFlow 动作     | 页面行为                         | 服务端行为                           |
| ----------------- | -------------------------------- | ------------------------------------ |
| `ALLOW`           | 进入下一步或展示成功             | 继续业务事务                         |
| `WARN`            | 通常不打断，可展示安全提醒       | 放行并记录增强观测                   |
| `VERIFY`          | 打开 MFA、人机或设备验证页       | 暂停业务；验证后用新的阶段 ID 再决策 |
| `REVIEW`          | 展示“处理中”，禁止假成功         | 创建审核任务，不提前完成敏感事务     |
| `LIMIT`           | 展示稍后重试或活动限流           | 执行明确限频，不自动放大重试         |
| `DISABLE / BLOCK` | 展示统一失败结果，不泄露规则细节 | 拒绝业务操作并记录决策事实           |

页面不得展示命中表达式、阈值、名单来源或设备关联详情，避免向攻击者暴露规则。可以展示稳定的业务错误码和下一步操作。

## 3. 案例一：异常登录与撞库防护

### 3.1 页面与服务端接入点

```text
登录页提交账号与密码
  → 身份服务完成密码校验
  → 装载登录失败次数、IP 风险、设备信任和地理速度
  → RiskFlow eventType=LOGIN
  → ALLOW 后签发会话；VERIFY 后进入 MFA；REVIEW/BLOCK 不签发会话
```

不要在密码校验前调用风控并泄露账号是否存在。登录失败事件应异步上报，用于更新频控和后续规则。

### 3.2 核心字段与规则基线

| 字段               | 类型    | 来源                        |
| ------------------ | ------- | --------------------------- |
| `loginFailures10m` | number  | 登录审计/Redis 频控 Adapter |
| `ipRiskScore`      | number  | IP 风险 Adapter             |
| `deviceTrusted`    | boolean | 设备管理服务                |
| `geoVelocityKmh`   | number  | 最近成功登录位置计算        |

建议规则：

- `loginFailures10m >= 5`：`VERIFY`
- `ipRiskScore >= 85`：`BLOCK`
- `geoVelocityKmh > 900 && !deviceTrusted`：`REVIEW`

降级建议：账号安全场景优先 `VERIFY`，不要因为特征服务故障直接放行高风险登录。

## 4. 案例二：秒杀与机器抢购

### 4.1 页面与服务端接入点

```text
活动页点击抢购
  → 服务端校验登录、活动资格和限购
  → 装载 IP/设备频次和机器评分
  → RiskFlow eventType=FLASH_SALE_ORDER
  → 只有 ALLOW/WARN 才进入订单与库存原子事务
```

风控调用期间不要提前扣库存。`VERIFY` 完成后使用 `<attemptId>:post-verify` 作为新阶段幂等键重新决策。

### 4.2 核心字段与规则基线

| 字段                | 类型   | 来源                    |
| ------------------- | ------ | ----------------------- |
| `ordersLastMinute`  | number | 订单频控 Adapter        |
| `deviceAccounts24h` | number | 设备画像 Adapter        |
| `ipRequests10s`     | number | 网关/Redis 频控 Adapter |
| `stockBotScore`     | number | 机器流量模型 Adapter    |

建议规则：

- `stockBotScore >= 90`：`BLOCK`
- `ipRequests10s >= 20`：`LIMIT`
- `deviceAccounts24h >= 5`：`VERIFY`

资金与库存敏感场景收到 `degraded=true` 时不应把动作当作正常放行。完整的幂等、熔断和订单编排见[秒杀风控接入](flash-sale-risk-control.md)。

## 5. 案例三：优惠券薅羊毛识别

### 5.1 页面与服务端接入点

```text
领券页点击领取
  → 服务端校验活动和用户基础资格
  → 装载用户、设备、IP 和活动成本特征
  → RiskFlow eventType=COUPON_CLAIM
  → ALLOW 后发券；VERIFY 后增加验证；REVIEW 延迟到账；BLOCK 拒绝
```

页面不能自行判断“新用户”，该结论必须来自账户与营销资格服务。业务数据库仍需使用 `campaignId + subjectId + couponId` 唯一约束保证发券幂等。

### 5.2 核心字段与规则基线

| 字段                | 类型   | 来源                |
| ------------------- | ------ | ------------------- |
| `claims24h`         | number | 营销领用记录        |
| `deviceAccounts24h` | number | 设备画像 Adapter    |
| `ipAccounts1h`      | number | IP 聚合特征 Adapter |
| `campaignCostFen`   | number | 活动服务权威配置    |

建议规则：

- `claims24h >= 3`：`LIMIT`
- `deviceAccounts24h >= 8`：`BLOCK`
- `ipAccounts1h >= 20`：`REVIEW`

营销场景可以按活动成本配置不同降级策略：低价值权益可限量放行，高价值权益应延迟到账或进入审核。

## 6. 案例四：支付与提现交易风控

### 6.1 页面与服务端接入点

```text
支付/提现页提交申请
  → 服务端完成账户状态、余额、收款信息和金额校验
  → 装载频次、设备、收款方与账户画像
  → RiskFlow eventType=PAYMENT_SUBMIT 或 WITHDRAWAL_SUBMIT
  → ALLOW 后创建资金指令；VERIFY 强认证；REVIEW 冻结处理；BLOCK 拒绝
```

决策完成前不能创建可执行的出款指令。审核状态只能保存不可执行的业务申请，并使用同一 `decisionId` 关联后续处置。

### 6.2 核心字段与规则基线

| 字段                | 类型    | 来源                  |
| ------------------- | ------- | --------------------- |
| `amountFen`         | number  | 订单/资金服务权威金额 |
| `attempts1h`        | number  | 交易频控 Adapter      |
| `deviceAccounts24h` | number  | 设备画像 Adapter      |
| `payeeRiskScore`    | number  | 收款方风险 Adapter    |
| `newDevice`         | boolean | 设备管理服务          |

建议规则：

- `payeeRiskScore >= 90`：`BLOCK`
- `attempts1h >= 6`：`REVIEW`
- `newDevice && amountFen >= sceneThresholdFen`：`VERIFY`

资金安全场景默认采用 `FAIL_CLOSED` 或 `VERIFY_ONLY`，禁止因超时静默放行。具体策略必须经过风险负责人和资金负责人共同审批。

## 7. 结果回传与闭环

同步决策只回答“当前是否允许继续”。业务最终结果必须通过事件或 Webhook 反馈形成闭环，至少包含：

- `decisionId`：关联原始决策。
- `eventId`：结果事件幂等键。
- `businessResult`：成功、失败、取消、审核通过或确认欺诈。
- `occurredAt`：业务结果实际发生时间。
- `reasonCode`：稳定业务原因，不发送原始敏感 payload。

异步事件可能重复或乱序，消费者必须按 `eventId` 幂等，并同时保留业务发生时间与平台接收时间。

## 8. 接入验收清单

- 页面、App 和公开前端产物中不存在 RiskFlow Secret。
- 服务端从凭证解析可信 Scope，请求不能切换到其他租户、应用或环境。
- 同一业务尝试重试复用相同 `requestId / decisionId`。
- `VERIFY` 完成后使用新的阶段 ID，避免返回验证前的幂等结果。
- `REVIEW` 不展示业务成功，也不提前执行库存、发券或出款事务。
- 超时、`429`、`502`、`503`、`504` 只进行有界重试；`400/401/403` 不自动重试。
- 日志包含 `traceId`、可信 Scope 和业务主键，不输出 Secret、原始设备指纹或完整敏感 payload。
- 每个场景完成正常、风险、重复、超时、降级、跨租户和结果回传测试。
- 上线前完成历史回放、阈值评审、误杀率评估和回滚方案。

## 9. 实现状态

| 能力                               | 状态          | 说明                                       |
| ---------------------------------- | ------------- | ------------------------------------------ |
| 场景案例页面与 Sandbox 事件模板    | `implemented` | 开发者中心可复制或载入四套事件模板         |
| Decision API、事件接入、可信 Scope | `implemented` | 使用正式 OpenAPI 和凭证边界                |
| 秒杀业务编排示例                   | `implemented` | 仓库包含 Node.js 示例与测试                |
| 四套场景默认策略自动创建           | `planned`     | 当前规则为建议基线，不会自动发布到租户环境 |
| 基于租户历史数据的阈值推荐         | `planned`     | 需完成样本治理、回放和模型评估能力         |
