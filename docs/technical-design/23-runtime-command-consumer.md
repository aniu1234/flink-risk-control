# 23. Runtime Command Consumer 第一版

- 新增独立 `riskflow-config-distributor` 模块，避免控制面直接承担运行时消费职责。
- 使用 Kafka 官方 Consumer SDK，关闭自动提交，只有命令处理和 ACK 成功后才提交 offset。
- `RuntimeCommandHandler` 负责 PREPARE/ACTIVATE 业务处理，`RuntimeAckPublisher` 负责回执通道，均为可替换端口。
- Consumer 失败时发布 `FAILED` ACK，并保留 offset 以便重试；ACK 发布失败同样不提交 offset。
- Lombok 统一用于新模块配置对象和日志，版本由根 POM 管理。
