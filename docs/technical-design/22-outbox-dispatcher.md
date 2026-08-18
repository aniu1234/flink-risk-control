# 22. Outbox Dispatcher 实现状态

## Implemented

- 控制面事务只写 `outbox_event`，不在业务事务中直接调用 Kafka。
- Dispatcher 使用 Kafka 官方 Java SDK，配置 `acks=all` 和幂等 Producer。
- 事件按照 `eventKey` 作为 Kafka key，保证同一发布聚合的分区顺序。
- 发送成功后写回 `SENT`；失败按指数退避进入 `RETRYING`，超过次数进入 `FAILED`。
- Dispatcher 默认关闭，生产环境通过 `RISKFLOW_OUTBOX_DISPATCHER_ENABLED=true` 开启。

## In progress

- 当前使用单进程 in-flight 去重，消费端按 `eventKey/eventId` 保持幂等。
- 继续补齐发送失败、进程重启、重复投递和 DLQ 验收。

## Planned

- 增加数据库租约抢占，支持 Dispatcher 多实例并发部署。
- 增加积压、重试耗尽和发送延迟指标及告警。
