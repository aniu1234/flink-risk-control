# 22. Outbox Dispatcher 第一版

- 控制面事务只写 `outbox_event`，不在业务事务中直接调用 Kafka。
- Dispatcher 使用 Kafka 官方 Java SDK，配置 `acks=all` 和幂等 Producer。
- 事件按照 `eventKey` 作为 Kafka key，保证同一发布聚合的分区顺序。
- 发送成功后写回 `SENT`；失败按指数退避进入 `RETRYING`，超过次数进入 `FAILED`。
- Dispatcher 默认关闭，生产环境通过 `RISKFLOW_OUTBOX_DISPATCHER_ENABLED=true` 开启。
- 当前版本使用单进程 in-flight 去重；多实例部署依赖 Kafka 消费端按 `eventKey/eventId` 幂等，下一阶段增加数据库租约抢占。
