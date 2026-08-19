# B2-02 Decision API 可信 Scope 验收记录

- 任务 ID：`B2-02`
- 验收日期：`2026-08-18`
- 结果：`PASS`
- 技术基线：Java 17、Spring Boot 3.2、Redisson 4.4、MySQL 8.4、Redis 7.4

## 验收范围

- Control 通过内部服务断言解析应用凭证，不向调用方返回 Secret 或哈希。
- Online 从凭证解析结果注入 `tenantId/workspaceId/appId/environmentId`，不信任请求体 Scope。
- 缺失、错误凭证返回 `401`，请求体 Scope 越权返回 `403`。
- 凭证解析结果使用 Redisson 短 TTL 缓存，缓存键不包含明文 Secret。
- OpenAPI 入口固定为 `POST /openapi/v1/decisions/evaluate`。

验收数据：[`../../db/fixtures/B2-02-trusted-scope.sql`](../../db/fixtures/B2-02-trusted-scope.sql)。

## Reactor 测试

执行：

```bash
mvn -pl services/riskflow-control,services/riskflow-online -am test
```

结果：

```text
Tests run: 28, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

新增覆盖包括 SHA-256 凭证校验、有效期与状态校验、可信 Scope 注入、权限检查和 Scope 防伪。

## 真实链路验收

隔离环境启动 MySQL、Redis、Control 和 Online，使用内部服务断言与测试 API Key 执行以下场景：

| 场景                               |  期望 |  实际 |
| ---------------------------------- | ----: | ----: |
| Control 解析有效凭证               | `200` | `200` |
| Control 拒绝错误 Secret            | `401` | `401` |
| Control 拒绝缺失服务断言           | `401` | `401` |
| Online 拒绝缺失凭证                | `401` | `401` |
| Online 拒绝错误凭证                | `401` | `401` |
| Online 拒绝伪造租户 Scope          | `403` | `403` |
| Online 注入可信 Scope 后进入运行时 | `503` | `503` |

最后一个场景关闭了运行时快照消费者，因此预期返回 `DECISION_UNAVAILABLE`。该结果证明请求已通过凭证认证和 Scope 注入，并在运行时快照边界停止，而不是被鉴权层拒绝。

Redis DB 1 中只生成一个 `riskflow:online:credential:v1:*` 缓存键；键使用凭证摘要构造，未出现测试 Secret 明文。

## 启动兼容性修复

真实启动发现根工程为 Flink 管理的 `slf4j-api 1.7.36` 会传递到 Online，与 Spring Boot 3 的 Logback 冲突。Online 模块现局部覆盖为 `slf4j-api 2.0.9`，不改变 Flink 数据面的 1.7 兼容基线。

## 验收结论

Decision API 不再信任调用方提交的租户 Scope；凭证解析、服务端 Scope 注入、越权拒绝和敏感缓存键边界均成立，`B2-02` 退出条件满足。
