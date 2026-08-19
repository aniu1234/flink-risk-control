# ADR-010：采用分层前沿技术栈

> 状态：已接受，关键组件以 PoC 通过为上线门槛  
> 日期：2026-08-18  
> 取代：ADR-009 中“内部统一采用 Dubbo”的部分结论

## 1. 背景

RiskFlow 当前工程存在三种运行时诉求：

- 控制面需要快速迭代、事务一致性和完整 SaaS 管理能力。
- 在线决策需要低延迟、可预测、可降级和独立扩展。
- Flink 数据面需要稳定状态、事件时间、CEP、Savepoint 和 Connector 兼容性。

当前根 POM 仍以 Java 8 为编译基线，Web 模块单独使用 Java 17，Flink 版本为 2.2.1，规则引擎为 Aviator，消息契约主要依赖手写 JSON。若直接把所有模块升级到同一套“最新版本”，会放大运行时、序列化和状态迁移风险。

## 2. 决策

采用“前沿架构、稳定内核、分层演进”的技术路线：

| 能力       | 最终选型                                                      | 采用边界                                                 |
| ---------- | ------------------------------------------------------------- | -------------------------------------------------------- |
| 控制面     | Java 25 LTS + Spring Boot 4.1                                 | 新控制面和平台 API；现有 Web 模块分阶段迁移              |
| 在线决策   | Java 25 + Spring Boot 4.1 + Virtual Threads                   | 仅用于有界 I/O；规则执行和缓存访问仍有 deadline/bulkhead |
| 流式计算   | Flink 2.3.0 + Java 17 + CEP/DataStream/SQL                    | 独立 Maven 模块、独立镜像、独立状态和发布链路            |
| 规则语言   | CEL 兼容表达式 + 编译 IR                                      | Aviator 作为迁移兼容层，不新增 Aviator 专属语法          |
| 事件契约   | OpenAPI 3.1、AsyncAPI 3.0、JSON Schema、Protobuf              | REST、消息、Webhook、跨进程 RPC 分别使用合适契约         |
| 边缘网关   | Envoy Gateway + Kubernetes Gateway API                        | 统一 TLS、认证、限流、灰度、HTTP/gRPC 路由               |
| 消息总线   | Kafka 4.3.x KRaft + Schema Registry                           | 事件、事实、用量、Outbox、重放和 DLQ                     |
| 在线状态   | Redis 8.x Cluster                                             | 幂等、特征、窗口、限流和短期缓存；不保存权威事实         |
| 事务事实   | MySQL 8.0.x                                                   | V1 继续承载已经梳理的控制面和业务事实 Schema             |
| 分析与归档 | ClickHouse + S3/Paimon                                        | 风险分析、看板、用量投影、原始事件和审计归档             |
| 长流程     | Temporal                                                      | 开通、通知、导出、计费补偿和支持流程；不进入同步决策路径 |
| 可观测性   | OpenTelemetry SDK + Collector + Prometheus/Grafana/Loki/Tempo | 统一 OTLP、采样、脱敏、批处理和多后端导出                |
| 部署       | Kubernetes + Flink Kubernetes Operator + Argo CD              | 多环境、声明式发布、灰度、回滚和状态作业管理             |

## 3. 为什么这样选

### 3.1 选择 Java 25，但不强行统一 Flink JDK

Java 25 是当前 LTS，可用于控制面和在线决策；Spring Boot 4.1 已提供 Java 17 至 Java 26 的支持范围。Flink 数据面单独使用 Java 17，避免将控制面升级节奏与 Flink Connector、Savepoint 和状态序列化绑定。

### 3.2 选择 Flink 2.3，而不是继续停留在 2.2.1

Flink 2.3.0 是当前稳定版本，继续使用 CEP，同时把标准化事件、聚合和事实投影逐步迁移到 DataStream/SQL。升级必须通过 Savepoint、Connector、序列化、反压和恢复 PoC，不以修改版本号代替验证。

### 3.3 选择 CEL，而不是继续扩展 Aviator

风控规则需要类型约束、函数白名单、资源预算、可解释和跨在线/流式复用。CEL 更适合作为受限策略语言；迁移期保留 Aviator 只读兼容执行，通过双执行对账后再切换。

### 3.4 选择 ClickHouse 和对象湖，但不替代事务库

MySQL 继续保存权威交易事实、规则、发布、账单和审计元数据；ClickHouse 负责大规模聚合和实时看板；S3/Paimon 保存原始事件和归档事实。任何分析投影都能回溯到 `decision_id`、`event_id`、`usage_event_id` 和 Scope。

### 3.5 选择标准契约，减少平台耦合

对外 REST 使用 OpenAPI，Kafka/Webhook 使用 AsyncAPI，跨语言 RPC 使用 Protobuf/gRPC。模块化单体内部优先进程内调用，只有真正需要独立扩展、跨语言或独立发布的服务才建立 gRPC 边界。

## 4. 迁移策略

1. 第一阶段拆分 Maven 运行时：控制面/在线决策与 Flink Job 不共享 Flink 依赖，根 POM 取消 Java 8 作为目标基线。
2. 第二阶段升级 Flink 到 2.3.0，完成 Savepoint、Kafka Connector、序列化和恢复演练。
3. 第三阶段建立事件契约仓库，新增 AsyncAPI/Schema Registry，旧 JSON 入口通过适配层兼容。
4. 第四阶段引入 CEL 双执行，命中结果、耗时、异常、解释和版本全部对账。
5. 第五阶段将风险、用量和审计查询投影到 ClickHouse；MySQL 继续作为权威写入源。
6. 第六阶段把开通、通知、导出、计费补偿迁移到 Temporal；原有定时任务保留回退路径。
7. 第七阶段使用 Envoy Gateway、OTel Collector 和 Flink Kubernetes Operator 完成 staging 验证，再灰度生产。

## 5. 不能省略的 PoC 门槛

- Java 25 + Spring Boot 4.1：依赖树、MyBatis-Plus、Redis 客户端、镜像、GC 和启动时间。
- Flink 2.3 + Java 17：CEP、Kafka Connector 5.x、Savepoint、状态 TTL、序列化和反压恢复。
- CEL：与 Aviator 的结果一致性、规则解释、超时和资源上限。
- Kafka 4.3 KRaft：升级、扩分区、Schema 兼容、ACL、跨可用区恢复和 DLQ。
- ClickHouse：实时摄入、迟到修订、租户过滤、冷热分层和 MySQL 对账。
- Temporal：Workflow 版本、重复投递、补偿、Worker 故障和历史重放。

任何 PoC 未通过时，只回退对应组件，不回退整个架构；例如在线服务可以先使用 Java 21/Spring Boot 3.5，Flink 可以暂留 2.2.1，但不能改变事件契约、事实模型和租户隔离原则。

## 6. 官方参考

- [Java 25 官方发布说明](https://www.oracle.com/news/announcement/oracle-releases-java-25-2025-09-16/)
- [Spring Boot 系统要求](https://docs.spring.io/spring-boot/system-requirements.html)
- [Apache Flink 2.3.0 发布说明](https://flink.apache.org/2026/06/25/apache-flink-2.3.0-release-announcement/)
- [Apache Kafka 官方下载与支持版本](https://kafka.apache.org/community/downloads/)
- [Redis 8.0 官方文档](https://redis.io/docs/latest/develop/whats-new/8-0/)
- [Envoy Gateway 与 Kubernetes Gateway API](https://gateway.envoyproxy.io/docs/concepts/gateway-api/)
- [AsyncAPI 3.0 规范](https://www.asyncapi.com/docs/reference/specification/v3.0.0)
- [OpenTelemetry Collector](https://opentelemetry.io/docs/collector/)
- [ClickHouse 实时分析](https://clickhouse.com/use-cases/real-time-analytics)

## 7. 关联文档

- [目标系统架构](../01-target-architecture.md)
- [技术选型方案](../15-technology-stack.md)
- [在线决策引擎](../06-online-decision-engine.md)
- [Flink 流式计算](../07-flink-streaming-runtime.md)
- [部署、容灾与迁移](../12-deployment-and-migration.md)
