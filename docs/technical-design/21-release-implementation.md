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

## In progress

- 本地阶段使用 `runtime_snapshot_content` 保存快照正文；`content_uri` 已作为对象存储迁移边界保留。
- ACK HTTP Adapter 已可回写控制面，生产接入仍需补齐网关鉴权和真实 workspace 路由。
- 发布持久化、重复命令、重复 ACK 和状态竞争测试继续补齐。

## Planned

- 使用 S3 SDK Adapter 保存生产快照正文。
- 使用 Temporal Java SDK 编排发布超时、失败补偿和可恢复长流程。
- 完成灰度发布、自动回滚和多实例租约治理。
