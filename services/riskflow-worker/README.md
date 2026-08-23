# riskflow-worker

状态：Phase 1 implemented。

当前能力：

- 使用 Kafka 官方 Java SDK 消费 `risk.decision.fact.v1`。
- 使用 `inbox_event` 的租户、Topic、Partition、Offset 唯一键实现幂等领取。
- 在单个 MySQL 事务中写入 `decision_fact`、`usage_ledger` 并完成 Inbox。
- 原始主体 ID 只写入 SHA-256 摘要。
- 最多重试 3 次，仍失败时写入 `risk.decision.fact.dlq.v1`。

通知、Webhook、Temporal Workflow 和 DLQ 人工重放仍为 planned。

Streaming 主任务只向 `risk.decision.fact.v1` 写不可变事实；MySQL、Redis 和 Webhook
副作用均由 Worker/Adapter 承担，不再由 Flink 判定算子直接执行。

启动前设置 `DECISION_FACT_WORKER_ENABLED=true`，默认端口为 `8092`。
