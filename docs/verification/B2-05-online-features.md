# B2-05 在线特征与降级验收记录

## 验收结论

- 状态：`DONE`
- 日期：`2026-08-18`
- 范围：Runtime Snapshot 环境策略、Redisson 热特征、特征新鲜度与完整性、总 deadline、三种 Fail Policy、DecisionResponse、DecisionFact、Worker 降级事实持久化和敏感日志检查。

## 自动化测试

完整模块门禁：

```bash
mvn -pl contracts,libs/riskflow-platform-kernel,services/riskflow-control,services/riskflow-online,services/riskflow-worker -am install
```

结果：Reactor 构建成功，累计 `52` 个测试，`0` 失败、`0` 错误、`0` 跳过。

StringCodec 互操作修复后又执行了受影响模块门禁：

```bash
mvn -pl services/riskflow-online -am install
```

结果：Contracts、Platform、Decision Kernel、Config Distributor 和 Online 全部成功，累计 `23` 个测试通过。

## 真实链路验收

隔离环境：

- MySQL `8.4`：`127.0.0.1:13324`
- Redis `7.4`：`127.0.0.1:16387`
- Kafka KRaft `8.1.0`：`127.0.0.1:19094`
- Control：`127.0.0.1:18094`
- Online：`127.0.0.1:18100` 至 `18103`，四个隔离 Runtime Snapshot 实例
- Worker：独立无 Web 进程

结果：

| 场景                                    | 决策结果                                                                     | 事实结果                 |
| --------------------------------------- | ---------------------------------------------------------------------------- | ------------------------ |
| Redis 特征缺失 + `FAIL_OPEN`            | `LOW + ALLOW`，`degraded=true`，原因 `FEATURES_MISSING`                      | `DEGRADED/is_fallback=1` |
| Redis 特征缺失 + `FAIL_CLOSED`          | `CRITICAL + BLOCK`，`degraded=true`                                          | `DEGRADED/is_fallback=1` |
| Redis 特征缺失 + `STATIC_ACTION=REVIEW` | `HIGH + REVIEW`，`degraded=true`                                             | `DEGRADED/is_fallback=1` |
| Redis 热特征 `velocity=5`               | 命中规则并返回 `HIGH + BLOCK`，`degraded=false`，`featureVersion=feature-v7` | `DECIDED/is_fallback=0`  |

最终计数：`decision_fact=4`、降级事实 `3`、`feature-v7=1`、`inbox_event=4`、`usage_ledger=4`。四个 Online 实例、Control 和 Worker 日志均未出现原始 `subjectId`。

## Redis 特征契约

Redis Key：

```text
riskflow:online:feature:v1:{tenant}:{workspace}:{app}:{environment}:{subjectSha256}
```

Value 使用 StringCodec 存储原始 JSON 信封：

```json
{
  "version": "feature-v7",
  "updatedAt": 1787049544000,
  "features": {
    "velocity": 5
  }
}
```

平台 Redis Adapter 为该契约提供独立的 StringCodec 限时读取，不修改已有幂等缓存的 JsonJacksonCodec 格式。

## 数据库与配置

- 全新数据库入口：`db/init/00-riskflow-schema.sql`、`db/init/10-runtime-compatibility.sql`。
- 验收 fixture：`db/fixtures/B2-05-online-feature.sql`。
- 特征最大年龄：`RISKFLOW_FEATURE_MAX_AGE_MS`，默认 `300000` 毫秒。
- 决策总预算来自激活 Runtime Snapshot 的 `decisionTimeoutMs`。

fixture 用法：

```bash
mysql -h 127.0.0.1 -u root -p riskflow_saas < db/fixtures/B2-05-online-feature.sql
```

## 验收期间修复

- 修正 Worker 降级事实 INSERT 的 SQL 占位符数量。
- 为 RedisClient 增加基于 Redisson StringCodec 的有界字符串读取，保证在线特征 JSON 与其他 SDK 互操作，同时不破坏现有幂等缓存格式。
- 验收脚本按 Kafka 命令协议设置 `CONFIG_ACTIVATE_REQUESTED` Key，并使用消费信号替代固定等待。
