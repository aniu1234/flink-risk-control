# B1-06 主链验收记录

- 任务 ID：`B1-06`
- 验收日期：`2026-08-18`
- 结果：`PASS`
- 基线：Java 17、Spring Boot 3.2、MySQL 8.4、Redis 7.4

## 验收范围

- 可信身份交换并创建控制面会话。
- 当前用户只能看到所属租户、工作空间、应用和环境。
- `DENY` 权限优先并隐藏无权菜单。
- 无会话访问租户路径返回 `401`。
- 使用租户 A 会话访问租户 B 路径返回 `404`，避免资源枚举。
- Refresh Token 成功轮换，旧 Token 重放返回 `409`。
- 退出后 Access Token 失效，持久化会话转为非活动状态。

## 自动化结果

执行：

```bash
RISKFLOW_BASE_URL=http://127.0.0.1:18087/api/v1 \
RISKFLOW_IDENTITY_ASSERTION='<32 bytes or longer secret>' \
./scripts/b1-mainline-acceptance.sh
```

结果：

```text
[PASS] login HTTP 201
[PASS] scopes HTTP 200
[PASS] available scopes exclude tenant B
[PASS] access HTTP 200
[PASS] DENY removes release menu
[PASS] no_session HTTP 401
[PASS] cross_tenant HTTP 404
[PASS] refresh HTTP 200
[PASS] refresh_replay HTTP 409
[PASS] logout HTTP 204
[PASS] logged_out HTTP 401
B1-06 mainline acceptance passed
```

数据库终态：

```text
identity_session.is_active = 0, count = 1
```

## 测试与契约

- OpenAPI 身份契约检查通过，版本 `1.5`，包含会话创建、刷新、Scope 和访问权限接口。
- Maven Reactor 测试通过 `22/22`，其中控制面 `13/13`。
- `TrustedScopeInterceptorTest` 通过 `4/4`：同 Scope、跨租户、无上下文和预检请求。

## 验收中修正

- 新增统一路径 Scope 拦截，阻断无会话和跨租户路径访问。
- Runner 的 `sessionPurpose` 对齐为数据库支持的 `WEB`。
- Runner 默认身份断言提升到至少 32 字节。
- Refresh Token 重放语义对齐为 `409 STATE_CONFLICT`。
- 不存在资源和不支持的方法分别返回 `404`、`405`，不再误报 `500`。
- 未预期异常记录脱敏的路径、`traceId` 和 `tenantId` 上下文。

## 验收结论

`AC-T01`、`AC-T03`、`AC-T09` 及 B1 主链退出条件满足，B1 阶段可以关闭并进入下一阶段。
