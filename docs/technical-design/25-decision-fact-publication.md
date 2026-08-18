# 25. DecisionFact 可靠发布与消费

## 1. 目标

`B2-04` 将同步决策请求、API 返回结果、Kafka 事实和 MySQL 最终事实通过 `requestId`、`decisionRequestId`、`decisionId`、`eventId` 串联。事实不得因 Kafka 短暂不可用而静默丢失。

## 2. 调用链

1. Online 在可信 CredentialScope 内执行规则并生成稳定的 `DecisionResponse`。
2. Online 构造不含原始 features 的 `DecisionFact`，通过内部 HTTP Adapter 提交 Control。
3. Control 在同一 MySQL 事务写入 `decision_request` 和 `outbox_event`。
4. 共享 Outbox Dispatcher 使用 Kafka SDK 将事实发布到 `risk.decision.fact.v1`。
5. Worker 使用 Kafka SDK 手动提交位点，先抢占 `inbox_event`，再在同一事务写入 `decision_fact`、`usage_ledger` 并完成 Inbox。

## 3. 幂等与补偿

- 请求幂等键：`tenantId + appId + environmentId + requestId`。
- 事实幂等键：`tenantId + decisionId`。
- Outbox 幂等键：`tenantId + aggregateType + aggregateId + eventType`。
- 消费幂等键：`tenantId + topic + partition + offset`。
- 重复提交同一请求返回首次 `decisionRequestId`；若请求存在但 Outbox 缺失，则自动补建 Outbox。
- 同一 `requestId` 关联不同 `decisionId` 或不同事件时返回冲突，不覆盖已接受事实。

## 4. 安全边界

- Online 不依赖 Control Mapper，也不直接创建 Kafka Client。
- Control 与 Online 通过 `RISKFLOW_INTERNAL_SERVICE_ASSERTION` 建立内部服务信任。
- `decision_request`、`decision_fact` 仅保存主体 SHA-256；原始 features 不进入事实事件和日志。
- Kafka Key 使用作用域与 `decisionId`，不包含原始 `subjectId`。

## 5. 当前状态

- Contracts、Online 事实网关、Control 事务 Outbox、Worker Inbox 幂等已实现。
- 状态：`DONE`。Reactor `48/48` 测试以及 MySQL、Redis、Kafka 真实链路验收均已通过。
- 首次决策、API 重放、Outbox 缺失补偿、Worker 重复消费和敏感日志门禁的证据见 [B2-04 验收记录](../verification/B2-04-decision-fact.md)。
