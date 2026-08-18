# 26. 在线特征与降级

## 1. 目标

`B2-05` 为同步决策增加可信 Redis 热特征、环境级降级策略和端到端总超时预算。依赖失败不得伪装为普通 `ALLOW`，API 响应、DecisionFact 和 MySQL 事实必须保留降级状态与原因。

## 2. 配置与依赖边界

- Control 生成 Runtime Snapshot 时固化 `failPolicy`、`staticFailAction`、`decisionTimeoutMs` 和每条规则的 `featureRefs`。
- Online 只消费版本化快照，不查询 Control 数据库。
- OnlineFeatureAdapter 是应用端口，RedissonOnlineFeatureAdapter 是 Redis SDK 基础设施实现。
- Redis Key 为 `riskflow:online:feature:v1:{tenant}:{workspace}:{app}:{environment}:{subjectSha256}`，不包含原始主体标识。

特征值采用版本化 JSON 信封：

```json
{
  "version": "feature-v7",
  "updatedAt": 1787047521000,
  "features": {
    "velocity": 5,
    "accountAgeDays": 120
  }
}
```

## 3. 特征合并与新鲜度

1. 请求 features 与 attributes 先组成基础上下文。
2. 若基础上下文已覆盖全部规则 `featureRefs`，不访问 Redis。
3. 若存在缺失特征，Adapter 在剩余 deadline 内读取完整热特征信封。
4. 热特征覆盖同名请求值，并校验版本、更新时间、完整性和 `RISKFLOW_FEATURE_MAX_AGE_MS`。
5. Key 缺失、信封非法、特征不完整、数据过期、Redis 异常或读取超时均进入环境降级策略。

## 4. 总预算与降级语义

- `decisionTimeoutMs` 来自激活快照，允许范围为 1 至 30000 毫秒。
- Online 使用 `System.nanoTime()` 建立单调 deadline；Redis 读取只获得当前剩余预算。
- 特征读取后和规则执行后再次检查 deadline。
- `FAIL_OPEN` 返回 `LOW + ALLOW`，但 `degraded=true`。
- `FAIL_CLOSED` 返回 `CRITICAL + BLOCK`，且 `degraded=true`。
- `STATIC_ACTION` 返回环境 `staticFailAction` 对应的风险等级，且 `degraded=true`。
- 未命中规则的普通 `LOW + ALLOW` 保持 `degraded=false`。

## 5. 事实与可观测字段

- DecisionResponse 和 DecisionFact 增加 `degraded`、`fallbackReason`、`featureVersion`、`latencyMs`。
- Worker 将降级事实写为 `decision_status=DEGRADED`、`is_fallback=1`，并保存 `fallback_reason`、`feature_version` 和 `latency_ms`。
- 原始特征不进入 DecisionFact 或业务日志。

## 6. 当前状态

- Contracts、Runtime Snapshot、Redisson 特征 Adapter、deadline 编排、降级事实持久化和专项单测已实现。
- 状态：`DONE`。Reactor `52/52` 测试及 Redis、MySQL、Kafka 真实故障链路均已通过。
- `FAIL_OPEN`、`FAIL_CLOSED`、`STATIC_ACTION`、热特征命中和敏感日志门禁证据见 [B2-05 验收记录](../verification/B2-05-online-features.md)。
