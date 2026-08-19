# Middleware SDK 使用规范

## 1. 总原则

业务模块不得直接依赖中间件客户端、连接池或序列化实现。所有中间件调用必须经过平台 Adapter，统一处理配置、超时、重试、连接生命周期、指标和故障降级。

```text
Domain/Application -> Port -> Infrastructure Adapter -> Official SDK -> Middleware
```

## 2. SDK 选型

| 中间件            | SDK/客户端                                  | 使用边界                                                             |
| ----------------- | ------------------------------------------- | -------------------------------------------------------------------- |
| Redis/Valkey      | Redisson 4.4.x                              | `riskflow-platform-kernel` 统一封装对象、TTL、锁、限流和集群配置     |
| Kafka             | Apache Kafka Client + Flink Kafka Connector | Kafka Producer/Consumer 只在消息 Adapter 和 Flink Source/Sink 中出现 |
| MySQL             | MySQL Connector/J + MyBatis-Plus            | 数据库连接、事务和 SQL 访问只在 Repository/Mapper 层出现             |
| ClickHouse        | ClickHouse 官方 Java Client/JDBC            | 只在 Analytics Projection 和查询 Adapter 中出现                      |
| S3/Object Storage | AWS SDK for Java 2.x                        | 快照、归档和大对象访问统一由 ObjectStoragePort 实现                  |
| Temporal          | Temporal Java SDK                           | Webhook、发布、迁移和补偿工作流统一由 Worker 调用                    |
| OpenTelemetry     | OpenTelemetry Java SDK/Agent                | Trace、Metric、Log 由 instrumentation 层统一接入                     |
| Protobuf/gRPC     | Protobuf Java Runtime + gRPC Java           | 仅用于跨进程内部服务调用，不用于领域内部调用                         |

## 3. Redis 适配规则

项目已将原 Jedis 适配切换到 Redisson SDK：

- `RedisClient` 是平台 Adapter，不是业务 SDK 暴露层。
- 业务模块不得引用 `org.redisson.*`，只能依赖平台接口或 `RedisClient`。
- Key 必须由统一 KeyBuilder 生成并包含租户范围。
- TTL、锁、限流、幂等和分布式集合必须选择对应的 Redisson 对象，不手写 Redis 命令。
- 连接超时、重试、集群/单机模式和密码必须由环境配置注入，禁止硬编码。

## 4. 生命周期与故障规则

1. SDK 客户端由模块启动生命周期创建，由模块关闭生命周期释放。
2. 所有请求必须配置连接超时、命令超时和有限重试；禁止无限重试。
3. Adapter 必须暴露成功率、延迟、连接数、重试数和失败类型指标。
4. SDK 异常必须转换为领域可识别的故障类型，不能把客户端异常直接泄漏到 API。
5. 更换 SDK 时只改 Adapter 和兼容测试，领域层和契约层不随客户端变更。
