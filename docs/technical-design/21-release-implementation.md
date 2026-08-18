# 21. 发布阶段第一版实现

当前已实现：

- `config_release` 发布单创建。
- 从 `rule_set` 当前批准版本生成 `runtime_snapshot`。
- 快照内容、SHA-256 摘要和元数据持久化。
- 发布状态 `DRAFT -> APPROVED -> DEPLOYING -> ACTIVE/FAILED`。
- 运行时回执按 `releaseId + runtimeType + instanceId + stage` 幂等保存。
- 只有达到预期 `expectedRuntimeCount` 的 `ACTIVE` 回执才激活快照。
- 激活新快照前自动将旧快照标记为 `DEPRECATED`。
- 发布进入 `DEPLOYING` 时，同一事务写入 `CONFIG_PREPARE_REQUESTED` Outbox 事件，避免数据库提交成功但发布命令丢失。

本地开发阶段使用 `runtime_snapshot_content` 保存快照内容；生产环境仍计划替换为 S3 SDK Adapter，`content_uri` 保持不变。发布命令 Outbox、Kafka 分发以及 Online 的 PREPARE/ACTIVATE ACK 已实现 Phase 1；Temporal Durable Workflow、发布超时、失败补偿和回滚仍为 planned。
