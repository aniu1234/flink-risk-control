# 21. 发布链路实现状态

## Implemented

- `config_release` 发布单创建。
- 从 `rule_set` 当前批准版本生成 `runtime_snapshot`。
- 快照内容、SHA-256 摘要和元数据持久化。
- 发布状态 `DRAFT -> APPROVED -> DEPLOYING -> ACTIVE/FAILED`。
- 运行时回执按 `releaseId + runtimeType + instanceId + stage` 幂等保存。
- 只有达到预期 `expectedRuntimeCount` 的 `ACTIVE` 回执才激活快照。
- 激活新快照前自动将旧快照标记为 `DEPRECATED`。
- 发布进入 `DEPLOYING` 时，同一事务写入 `CONFIG_PREPARE_REQUESTED` Outbox 事件，避免数据库提交成功但发布命令丢失。
- Outbox Dispatcher 使用 Kafka SDK 将发布命令分发到运行时命令 Topic。
- Online 运行时已消费 PREPARE/ACTIVATE 命令，校验快照 checksum、原子切换版本并回写 READY/ACTIVE/FAILED ACK。
- 发布单持久化当前阶段、ACK 截止时间、阶段尝试次数、失败原因和自动回滚策略。
- 数据库 Reconciler 对超时发布执行有界重试；达到上限后创建独立的 `ROLLBACK` 发布单。
- Online 与 Flink 仅在显式 `CONFIG_ROLLBACK_REQUESTED` 或 ROLLBACK 发布上下文中允许激活较低版本。
- 控制台展示 ACK deadline、尝试进度、失败原因和回滚发布单，并支持授权后的人工回滚。

## In progress

- 本地阶段使用 `runtime_snapshot_content` 保存快照正文；`content_uri` 已作为对象存储迁移边界保留。
- ACK HTTP Adapter 已可回写控制面，生产接入仍需补齐网关鉴权和真实 workspace 路由。
- 真实 MySQL/Kafka/Online/Flink 环境下的重复命令、重复 ACK、超时竞争和自动回滚故障注入继续补齐。

## Planned

- 使用 S3 SDK Adapter 保存生产快照正文。
- 使用 Temporal Java SDK 承接更长周期的灰度发布编排和人工审批等待。
- 完成灰度指标门禁和多实例租约治理。
