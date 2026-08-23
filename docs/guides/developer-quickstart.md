# 开发者快速接入

## 1. 目标

本指南完成一条最小可验证链路：

```text
创建试用租户 → 完成试用权益与凭证 → 保存一次性 Secret → 调用在线决策
```

控制面默认地址为 `http://127.0.0.1:8080`，在线决策面默认地址以本地部署配置为准。控制面和在线决策面是两个独立进程，不能把控制面 `/api/v1/decisions` 示例当作生产在线入口。

## 2. 准备变量

```bash
export RISKFLOW_CONTROL_URL='http://127.0.0.1:8080'
export RISKFLOW_ONLINE_URL='http://127.0.0.1:8090'
export RISKFLOW_REQUEST_ID='onboard-acme-001'
export RISKFLOW_PLATFORM_ACCESS_TOKEN='replace-with-platform-session-token'
```

示例中的 ID 和 Secret 只放在当前终端会话；不要写入 `.env`、Shell 历史共享文件或 Git。

## 3. 创建基础作用域

可以运行仓库示例：

```bash
RISKFLOW_CONTROL_URL="$RISKFLOW_CONTROL_URL" \
RISKFLOW_ONBOARDING_REQUEST_ID="$RISKFLOW_REQUEST_ID" \
RISKFLOW_ACCESS_TOKEN="$RISKFLOW_PLATFORM_ACCESS_TOKEN" \
bash examples/tenant-onboarding/onboard.sh
```

也可以直接调用：

```bash
curl -sS -X POST "$RISKFLOW_CONTROL_URL/api/v1/platform/tenant-onboardings" \
  -H 'Content-Type: application/json' \
  -H "Authorization: Bearer $RISKFLOW_PLATFORM_ACCESS_TOKEN" \
  -H "X-Request-Id: $RISKFLOW_REQUEST_ID" \
  -H 'X-Trace-Id: trace-onboard-acme-001' \
  --data @examples/tenant-onboarding/request.json
```

从响应保存：

- `onboardingTaskId`
- `tenant.tenantId`
- `workspace.workspaceId`
- `application.appId`
- `environments[0].environmentId`

这一步结束时租户仍是 `PENDING`，不能直接承载生产流量。

## 4. 完成试用入驻

```bash
export RISKFLOW_TASK_ID='onb_xxx'
export RISKFLOW_WORKSPACE_ID='wsp_xxx'
export RISKFLOW_APP_ID='app_xxx'
export RISKFLOW_ENVIRONMENT_ID='env_xxx'

curl -sS -X POST \
  "$RISKFLOW_CONTROL_URL/api/v1/platform/tenant-onboardings/$RISKFLOW_TASK_ID/complete" \
  -H 'Content-Type: application/json' \
  -H "Authorization: Bearer $RISKFLOW_PLATFORM_ACCESS_TOKEN" \
  -H 'X-Request-Id: complete-acme-001' \
  -H 'X-Trace-Id: trace-complete-acme-001' \
  --data "{
    \"workspaceId\": \"$RISKFLOW_WORKSPACE_ID\",
    \"appId\": \"$RISKFLOW_APP_ID\",
    \"environmentId\": \"$RISKFLOW_ENVIRONMENT_ID\",
    \"adminEmail\": \"owner@example.com\",
    \"adminName\": \"Tenant Owner\",
    \"planCode\": \"trial\",
    \"planVersion\": \"v1\",
    \"credentialName\": \"trial-default\",
    \"credentialScopes\": [\"decision.evaluate\", \"event.ingest\"]
  }"
```

成功响应满足：

- `status = DONE`
- `tenantStatus = TRIAL`
- 已创建首位管理员和 Owner 角色
- 已创建试用订阅与权益快照
- `credential.displayOnce = true`

立即保存：

```text
credential.credential.keyId
credential.clientSecret
```

重放同一完成请求或并发完成会返回 `409`，不会创建第二套管理员、订阅或凭证。

## 5. 调用在线决策

在线 API 使用以下认证格式：

```text
Authorization: RiskFlowKey <keyId>:<clientSecret>
```

```bash
export RISKFLOW_TENANT_ID='ten_xxx'

# 依次粘贴 keyId 和 clientSecret；Secret 输入不回显，也不会写入命令历史
read -r RISKFLOW_KEY_ID
read -r -s RISKFLOW_CLIENT_SECRET
export RISKFLOW_KEY_ID RISKFLOW_CLIENT_SECRET

curl -sS -X POST "$RISKFLOW_ONLINE_URL/openapi/v1/decisions/evaluate" \
  -H 'Content-Type: application/json' \
  -H "Authorization: RiskFlowKey $RISKFLOW_KEY_ID:$RISKFLOW_CLIENT_SECRET" \
  --data "{
    \"requestId\": \"req-login-001\",
    \"decisionId\": \"dec-login-001\",
    \"tenantId\": \"$RISKFLOW_TENANT_ID\",
    \"workspaceId\": \"$RISKFLOW_WORKSPACE_ID\",
    \"appId\": \"$RISKFLOW_APP_ID\",
    \"environment\": \"$RISKFLOW_ENVIRONMENT_ID\",
    \"subjectId\": \"user-10086\",
    \"eventType\": \"LOGIN\",
    \"runtimeProfileVersion\": \"v1\",
    \"occurredAt\": $(date +%s000),
    \"features\": {\"ipRiskScore\": 42},
    \"attributes\": {\"channel\": \"web\"}
  }"
```

请求体中的作用域只是“一致性声明”。在线服务以凭证解析出的可信作用域为准；声明其他租户、应用或环境会返回 `403`，不会切换凭证作用域。

首次调用如果尚未发布活动运行时快照，可能返回 `503 DECISION_UNAVAILABLE`。这表示认证和作用域校验已经通过，但仍需在控制台完成策略发布。

## 6. 幂等与重试

- 同一业务决策重试必须复用相同 `requestId` 和 `decisionId`。
- 网络超时后先使用原 ID 重试，禁止生成新 ID 导致重复决策事实。
- `401` 表示认证格式错误、凭证不存在、Secret 错误或凭证已失效。
- `403` 表示凭证权限不足或请求体作用域与凭证不一致。
- `409` 表示资源状态或幂等冲突，客户端应读取最新状态后处理。
- `503` 表示运行时快照或依赖不可用，按环境降级策略处理，禁止无上限重试。

## 7. 契约与类型生成

权威契约：

- 控制面：[riskflow-control.yaml](../../contracts/openapi/riskflow-control.yaml)
- 在线决策面：[riskflow-online.yaml](../../contracts/openapi/riskflow-online.yaml)
- 风险运营：[riskflow-operations.yaml](../../contracts/openapi/riskflow-operations.yaml)

前端修改契约后执行：

```bash
cd frontend
npm run check:api
```

该命令重新生成 TypeScript 类型并检查提交产物是否漂移。禁止为绕过编译错误在页面内重新手写一套 DTO。
