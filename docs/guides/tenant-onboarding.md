# 租户试用入驻开发与使用指南

## 1. 能力状态

当前为 **implemented**：控制面通过一个同步事务完成试用入驻的基础 Scope，创建以下资源：

```text
tenant(PENDING)
└── workspace(ACTIVE, 默认工作空间)
    └── application(DRAFT)
        └── app_environment(OFFLINE, 至少一个)
```

同时写入 `onboarding_task`，任务类型为 `TRIAL_SETUP`、状态为 `IN_PROGRESS`、完成度为 `40%`、当前步骤为 `BASE_SCOPE_READY`。

`B5-02` 通过 `POST /api/v1/tenant-onboardings/{taskId}/complete` 续接首位管理员、Owner 角色、试用订阅、权益快照和一次性凭证，并在同一事务内将租户转为 `TRIAL`、任务转为 `DONE`。生产环境审批、规则自动发布和专属资源路由仍为 `B5-03` planned 能力；试用完成不代表允许生产流量。

## 2. 接口

`POST /api/v1/tenant-onboardings`

请求头：

| 请求头          |     必填 | 说明                                                                                        |
| --------------- | -------: | ------------------------------------------------------------------------------------------- |
| `X-Request-Id`  |       是 | 最长 64 字符的业务幂等键；一次入驻固定使用同一个值                                          |
| `X-Operator-Id` |       否 | 平台操作人 ID，写入审计字段                                                                 |
| `X-Trace-Id`    |       否 | 链路追踪 ID                                                                                 |
| `Authorization` | 部署决定 | OpenAPI 定义为 Bearer JWT；本地直连尚未实现平台级管理员鉴权，生产必须由网关限制为平台管理员 |

最小请求只需提供租户和应用。省略 `workspace` 时创建 `default / Default Workspace`；省略 `environments` 时创建一个 `sandbox` 同步决策环境。

```json
{
  "tenant": {
    "tenantCode": "acme_demo",
    "tenantName": "Acme Demo",
    "contactName": "Alice",
    "contactEmail": "alice@example.com"
  },
  "application": {
    "appCode": "checkout",
    "appName": "Checkout Risk",
    "appType": "ECOMMERCE",
    "sandbox": true,
    "demo": true
  }
}
```

成功返回 `201 Created`：

```json
{
  "onboardingTaskId": "onb_xxxxxxxxxxxxxxxxxxxxxx",
  "status": "BASE_SCOPE_READY",
  "tenant": {
    "tenantId": "ten_xxxxxxxxxxxxxxxxxxxxxx",
    "tenantCode": "acme_demo",
    "status": "PENDING"
  },
  "workspace": {
    "workspaceId": "wsp_xxxxxxxxxxxxxxxxxxxxxx",
    "workspaceCode": "default",
    "status": "ACTIVE"
  },
  "application": {
    "appId": "app_xxxxxxxxxxxxxxxxxxxxxx",
    "appCode": "checkout",
    "status": "DRAFT"
  },
  "environments": [
    {
      "environmentId": "env_xxxxxxxxxxxxxxxxxxxxxx",
      "environment": "sandbox",
      "status": "OFFLINE"
    }
  ]
}
```

示例只保留关键字段，实际响应以 [OpenAPI 契约](../../contracts/openapi/riskflow-control.yaml) 为准。

## 3. 完整调用示例

### 3.1 创建基础作用域

直接运行仓库示例：

```bash
RISKFLOW_CONTROL_URL=http://127.0.0.1:8080 \
RISKFLOW_ONBOARDING_REQUEST_ID=onboard-acme-demo-001 \
bash examples/tenant-onboarding/onboard.sh
```

也可以直接调用：

```bash
curl -i -X POST http://127.0.0.1:8080/api/v1/tenant-onboardings \
  -H 'Content-Type: application/json' \
  -H 'X-Request-Id: onboard-acme-demo-001' \
  -H 'X-Operator-Id: platform-admin-001' \
  -H 'X-Trace-Id: trace-onboard-acme-demo-001' \
  --data @examples/tenant-onboarding/request.json
```

保存响应中的 `tenantId`、`workspaceId`、`appId` 和 `environmentId`。后续创建凭证、策略集和发布单时，四个 ID 必须作为完整租户作用域一起传递，不能只使用 `tenantId`。

### 3.2 完成试用身份、权益与凭证

使用基础作用域响应中的任务和资源 ID：

```bash
curl -i -X POST \
  http://127.0.0.1:8080/api/v1/tenant-onboardings/onb_xxx/complete \
  -H 'Content-Type: application/json' \
  -H 'X-Request-Id: complete-acme-demo-001' \
  -H 'X-Operator-Id: platform-admin-001' \
  -H 'X-Trace-Id: trace-complete-acme-demo-001' \
  --data '{
    "workspaceId": "wsp_xxx",
    "appId": "app_xxx",
    "environmentId": "env_xxx",
    "adminEmail": "owner@example.com",
    "adminName": "Tenant Owner",
    "planCode": "trial",
    "planVersion": "v1",
    "credentialName": "trial-default",
    "credentialScopes": ["decision.evaluate", "event.ingest"]
  }'
```

成功响应返回 `status = DONE`、`tenantStatus = TRIAL`，以及首位管理员、Owner 角色、试用权益和凭证。`credential.clientSecret` 只在这次响应中返回；关闭终端或控制台弹窗前必须保存到 Secrets Manager/KMS。

完整的在线决策调用见[开发者快速接入](developer-quickstart.md)。

## 4. 幂等、事务与错误

- 整个层级与 `onboarding_task` 在一个 Spring 事务内写入；任一步失败都会回滚，不留下半套租户资源。
- `onboarding_task.source_request_id` 由唯一索引 `uk_onboarding_source_request` 保护。数据库迁移入口为 `V20260818_8__tenant_onboarding_idempotency.sql`。
- 已成功处理的 `X-Request-Id` 再次提交返回 `409 STATE_CONFLICT`，不会生成第二套资源。客户端收到超时后应先由平台侧核对该请求号，不应换新请求号盲目重试。
- 字段缺失、编码格式错误、环境名重复返回 `400 INVALID_REQUEST`。
- `tenantCode` 全局唯一；`workspaceCode` 在租户内唯一；`appCode` 在工作空间内唯一；环境名在应用内唯一。

编码格式统一为小写字母、数字、下划线或短横线。租户、工作空间和应用编码长度为 3–64；环境名长度为 2–32。

## 5. 代码结构与扩展约束

| 层                    | 入口                                                         | 职责                               |
| --------------------- | ------------------------------------------------------------ | ---------------------------------- |
| API                   | `tenant/api/TenantOnboardingController`                      | HTTP 状态、请求头和 DTO 边界       |
| Application           | `tenant/application/TenantOnboardingApplicationService`      | 事务、幂等检查和四级资源编排       |
| Existing applications | `Tenant/Workspace/Application/EnvironmentApplicationService` | 单资源校验、租户作用域检查和持久化 |
| Infrastructure        | `OnboardingTaskMapper`                                       | 只访问 `onboarding_task`           |
| Contract              | `contracts/openapi/riskflow-control.yaml`                    | 对外 HTTP 契约                     |

扩展入驻步骤时遵守以下边界：

1. 身份、套餐、凭证等副作用通过各自 application service 或 Adapter 调用，不在 Controller 直接操作 Mapper。
2. 同步数据库步骤可以加入当前事务；Kafka、邮件、工作流等跨进程副作用必须改为 Outbox/Temporal 编排，不能持有数据库事务等待远端响应。
3. 新增步骤必须继续传递 `tenantId + workspaceId + appId + environment`、`requestId` 和 `traceId`。
4. 身份、权益和凭证步骤完成后才能将当前 `TRIAL_SETUP` 任务置为 `DONE` 并把租户转为 `TRIAL`；生产上线另建 `PRODUCTION_ONLINE` 任务。

## 6. 数据库兼容与回滚

本次没有新增表或业务列，只为已有 `onboarding_task.source_request_id` 增加唯一索引。应用发布前先执行迁移；回滚说明见 `V20260818_8__tenant_onboarding_idempotency.rollback.md`。移除索引不会删除现有入驻数据，但旧应用失去数据库级并发幂等保护。

`B5-02` 复用已有 `plan`、`tenant_subscription` 和 `entitlement_snapshot` 表，并通过
`V20260818_9__trial_plan_baseline.sql` 安装 `trial:v1` 套餐。全新环境执行 `db/init/` 时会按
`00-riskflow-schema.sql`、`10-*`、`20-trial-plan.sql` 顺序完成初始化。

存量库迁移前先检查非空请求号是否重复：

```sql
SELECT source_request_id, COUNT(*) AS duplicate_count
  FROM onboarding_task
 WHERE source_request_id IS NOT NULL
 GROUP BY source_request_id
HAVING COUNT(*) > 1;
```

查询必须返回空集后才能增加唯一索引；历史 `NULL` 请求号可以保留，MySQL 唯一索引允许多行 `NULL`，因此旧数据与新代码兼容。
