# B2-01 同步决策幂等验收记录

- 任务 ID：`B2-01`
- 验收日期：`2026-08-18`
- 结果：`PASS`
- 技术基线：Java 17、Spring Boot 3.2、Redisson 4.4、Redis 7.4

## 验收范围

- 幂等边界包含 `tenantId/workspaceId/appId/environment/requestId`。
- 相同 Scope 的并发重复请求只执行一次规则决策。
- 重复调用返回首次决策的 `decisionId`、`eventId` 和完整响应。
- 相同 `requestId` 在不同租户或环境下不共享结果。
- Redis 访问仅通过平台 `RedisClient` 和在线基础设施 Adapter 完成。
- 锁等待、锁租约、结果 TTL 和客户端超时均有明确上限。

## Reactor 测试

执行：

```bash
mvn -pl services/riskflow-online -am test
```

结果：

```text
Tests run: 10, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

其中 `DecisionApplicationServiceTest` 验证同一租户 Scope 与 `requestId` 返回首次决策，应用层决策逻辑只执行一次。

## Redis 并发验收

隔离环境：Redis 7.4，独立 DB 15。

```text
[PASS] 8 concurrent calls executed once and returned the first decision
[PASS] tenant and environment scopes use independent idempotency entries
```

## 配置边界

| 配置                                        | 默认值 | 说明                     |
| ------------------------------------------- | -----: | ------------------------ |
| `RISKFLOW_DECISION_IDEMPOTENCY_TTL_SECONDS` |  86400 | 首次决策结果缓存时间     |
| `RISKFLOW_DECISION_LOCK_WAIT_MS`            |    300 | 获取幂等锁的最大等待时间 |
| `RISKFLOW_DECISION_LOCK_LEASE_MS`           |   5000 | 幂等锁自动释放时间       |
| `RISKFLOW_ONLINE_REDIS_TIMEOUT_MS`          |   1000 | Redis SDK 操作超时       |

## 验收结论

同步决策重复请求可以稳定返回原决策，不重复执行规则；租户和环境隔离成立，`B2-01` 退出条件满足。

## 非阻塞技术债

- Redisson 相关编译存在 deprecated API 提示，后续 SDK 升级任务中处理。
- SLF4J 绑定冲突已在 `B2-02` 的 Online 真实启动验收中修复；Flink 数据面继续保留 1.7 兼容基线。
