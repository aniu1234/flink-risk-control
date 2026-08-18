# 23. Runtime Command Consumer 实现状态

## Implemented

- `riskflow-config-distributor` 作为独立 SDK Adapter 模块，由 Online 运行时组合使用，控制面不承担运行时消费职责。
- 使用 Kafka 官方 Consumer SDK，关闭自动提交，只有命令处理和 ACK 成功后才提交 offset。
- `RuntimeCommandHandler` 负责 PREPARE/ACTIVATE 业务处理，`RuntimeAckPublisher` 负责回执通道，均为可替换端口。
- Consumer 失败时发布 `FAILED` ACK，并保留 offset 以便重试；ACK 发布失败同样不提交 offset。
- Lombok 统一用于新模块配置对象和日志，版本由根 POM 管理。

## In progress

- Online Adapter 已实现快照 checksum 校验、候选版本安装、原子激活和控制面 ACK 回写。
- 生产 ACK 通道仍需接入网关鉴权、workspace 路由和统一重试策略。

## Planned

- Flink Runtime 接入同一命令契约，并实现 Subtask 级 PREPARE/ACTIVATE ACK 聚合。
- 增加命令乱序、重复消费、毒消息、ACK 失败和 DLQ 契约测试。
