# 01. 目标系统架构

[返回技术方案目录](README.md)

> 状态：评审稿  
> 关联 PRD：第 1、6、7、8、11、13 章

## 1. 架构结论

V1.0 采用“模块化控制面 + 独立在线决策服务 + Flink 流式数据面”的三部分架构。

- 控制面优先采用模块化单体，保证事务一致性和交付速度。
- 在线决策服务独立部署，避免管理操作和报表查询影响低延迟链路。
- Flink 作业独立运行，只消费已验证的运行快照，不实时查询控制面数据库。
- Kafka 作为控制面与数据面的配置、事实、计量和补偿事件总线。
- MySQL 保存权威业务事实，Redis 只承担缓存、低延迟状态和实时限流。
- 企业租户通过 ResourceRoute 从共享池迁移到专属 Topic、作业、Redis 或数据库。
- 对外接入统一走 OpenAPI 3.1 与 AsyncAPI 3.0；边缘层采用 Envoy Gateway + Kubernetes Gateway API。平台内若发生服务拆分，跨进程接口采用 Protobuf/gRPC，模块化单体内部优先进程内调用。

## 2. 系统上下文

```mermaid
flowchart LR
    USER["平台与租户用户"] --> WEB["Ant Design Pro / 体验控制台 + 官网"]
    BIZ["租户业务系统"] --> GW["API Gateway"]
    DEV["租户 Kafka Producer"] --> KIN["Kafka 接入网关"]

    WEB --> CP["Control Plane API"]
    GW --> OD["Online Decision Service"]
    KIN --> KAFKA["Kafka Event Bus"]

    CP --> MYSQL["MySQL Control & Business DB"]
    CP --> REDIS["Redis"]
    CP --> KAFKA
    CP --> OBJ["Object Storage"]

    OD --> SNAP["Runtime Snapshot Cache"]
    OD --> FEATURE["Online Feature Store"]
    OD --> KAFKA

    KAFKA --> FLINK["Flink Risk Runtime"]
    FLINK --> REDIS
    FLINK --> MYSQL
    FLINK --> KAFKA

    KAFKA --> WORKER["Async Worker"]
    WORKER --> MYSQL
    WORKER --> NOTIFY["Email / SMS / IM / Webhook"]

    CP --> OBS["Logs / Metrics / Traces / Audit"]
    OD --> OBS
    FLINK --> OBS

## 2.1 平台边界与责任映射

SaaS 平台按职责分为四类能力边界：

- 平台运营面：租户、订阅、工单、支持、告警和计费入口。
- 租户运营面：成员、角色、应用、环境、规则、风险看板。
- 接入面：事件、凭证、SDK、Decision API、Webhook。
- 运行面：Flink CEP、在线决策、消息分发、异步任务与外部回调。

职责边界映射到技术模块：

| 能力域 | 模块 | 资源可见性 |
|---|---|---|
| 平台运营 | tenant-iam, entitlement, metering-billing, notification-support | 全平台元数据与授权后租户元数据 |
| 租户运营 | tenant-iam, strategy, release, risk-ops | 仅本租户 scope |
| 接入与执行 | application, identity, online-decision, flink-runtime | 本租户 app/environment scope |
| 基础治理 | identity, audit-governance, observability | 全量可观测，但按租户隔离聚合 |

该分层与 [ADR-007](adr/ADR-007-saas-platform-architecture-and-tenant-lifecycle.md) 一致：平台能力与租户能力使用统一作用域模型衔接，但不共享权限视图。
```

## 3. 逻辑分层

| 层级       | 组件                                                                                | 职责                                         |
| ---------- | ----------------------------------------------------------------------------------- | -------------------------------------------- |
| 体验层     | 官网、平台端、租户端、开发者中心                                                    | 页面、交互、租户/应用/环境上下文             |
| 边缘层     | WAF、API Gateway、Kafka 接入网关                                                    | TLS、认证、限流、幂等、TenantContext 注入    |
| 控制面     | IAM、Tenant、Entitlement、Application、Strategy、Release、RiskOps、Billing、Support | 管理权威配置和业务流程                       |
| 在线决策面 | Decision API、Feature Runtime、Rule Runtime、Decision Resolver                      | 在同步预算内返回决策                         |
| 流式数据面 | Kafka、Flink CEP、Rule Broadcast、Decision Sink                                     | 识别跨事件序列并输出风险事实                 |
| 异步任务面 | Outbox Relay、Webhook、Notification、Export、Metering Aggregator                    | 重试、补偿、聚合和长任务                     |
| 数据底座   | MySQL、Redis、Kafka、ClickHouse、S3/Paimon                                          | 事务事实、在线状态、事件流、实时分析和归档湖 |
| 治理底座   | KMS、Audit、OpenTelemetry、Feature Flag                                             | 安全、审计、统一观测和灰度                   |

## 4. 控制面模块

控制面先作为一个 Spring Boot 部署单元，但代码、数据库访问和事件以领域模块隔离。

| 模块                 | 权威数据                    | 对外能力           | 禁止行为               |
| -------------------- | --------------------------- | ------------------ | ---------------------- |
| identity             | 用户、身份源、会话、MFA     | 登录回调、账户安全 | 不保存租户角色         |
| tenant-iam           | 租户、成员、角色、邀请      | 租户与授权管理     | 不判断套餐权益         |
| entitlement          | 套餐、订阅、权益、配额      | 权益查询、订阅变更 | 不直接改运行时         |
| application          | 工作空间、应用、环境、凭证  | 接入资源管理       | 不保存规则内容         |
| strategy             | 策略、规则、版本、测试      | 草稿、校验、回放   | 不直接推送 Flink       |
| release              | 发布单、快照、ACK、运行档案 | 发布、灰度、回滚   | 不修改规则草稿         |
| risk-ops             | 风险、审核、处置、反馈      | 检索、标注、审核   | 不修改历史决策         |
| metering-billing     | 用量、账单、冲正            | 用量查询、账单生成 | 不参与实时决策         |
| notification-support | 消息、告警、工单、支持会话  | 投递与客户服务     | 不绕过授权读明文       |
| audit-governance     | 审计、数据请求、功能开关    | 审计检索、数据治理 | 审计不可被普通业务删除 |

模块间通过应用服务或领域事件交互；禁止跨模块 Mapper/Repository 直接写入其他模块表。

## 5. 部署单元

| 部署单元                | 状态            | 扩展方式               | 数据依赖               |
| ----------------------- | --------------- | ---------------------- | ---------------------- |
| risk-web-frontend       | 无状态          | CDN + 水平扩展         | Control Plane API      |
| risk-api-gateway        | 无状态          | 水平扩展               | Redis 限流、IAM 公钥   |
| risk-control-plane      | 轻状态          | 水平扩展               | MySQL、Redis、Kafka    |
| risk-online-decision    | 无状态/本地缓存 | 按 QPS 水平扩展        | Redis Feature、Kafka   |
| risk-config-distributor | 无状态          | 主备/水平扩展          | MySQL Outbox、Kafka    |
| risk-async-worker       | 无状态          | 按队列积压扩展         | Kafka、MySQL、对象存储 |
| flink-shared-pool-\*    | 有状态          | Slot/并行度/资源池扩展 | Kafka、State Backend   |
| flink-dedicated-\*      | 有状态          | 企业租户独立扩展       | 专属 Topic 与 State    |
| risk-analytics          | 读多写多/列式   | 按查询和摄入水平扩展   | ClickHouse、S3/Paimon  |
| temporal-worker         | 无状态          | 按工作流任务扩展       | Temporal、MySQL、Kafka |
| observability stack     | 平台服务        | 按数据量扩展           | 日志、指标、追踪存储   |

## 6. 核心同步链路

```mermaid
sequenceDiagram
    participant B as Business
    participant G as Gateway
    participant D as Decision Service
    participant F as Feature Store
    participant R as Rule Runtime
    participant K as Kafka

    B->>G: Evaluate + Credential + Idempotency-Key
    G->>G: Auth / TenantContext / Quota
    G->>D: Trusted DecisionRequest
    D->>F: Read and update bounded features
    F-->>D: FeatureSnapshot
    D->>R: Evaluate Active Snapshot
    R-->>D: Matched rules + final action
    D-->>G: DecisionResponse
    G-->>B: action / reason / versions
    D-->>K: DecisionFact + UsageEvent
```

同步响应不等待 MySQL 风险明细、Webhook 或统计聚合。异步留痕失败进入 Kafka 重试，不重新执行租户业务动作。

## 7. 核心异步链路

```mermaid
sequenceDiagram
    participant P as Tenant Producer
    participant I as Ingest Gateway
    participant K as Kafka
    participant F as Flink
    participant S as Decision Sinks
    participant C as Control Plane

    P->>I: Event + Credential
    I->>I: Validate / Tenant Envelope / Deduplicate
    I->>K: Trusted EventEnvelope
    K->>F: Partitioned Event
    F->>F: Watermark / CEP / Rules
    F->>K: DecisionFact
    K->>S: Persist / Cache / Webhook
    S->>C: Risk record and delivery status
```

## 8. 一致性边界

- 租户、成员和订阅变更使用 MySQL 本地事务。
- 跨模块事件采用 Transactional Outbox，保证数据库提交后最终发布。
- 规则发布不使用分布式事务，采用不可变快照、组件 ACK 和状态机。
- 决策事实不可修改；处置结果和投递状态作为关联事实追加。
- MySQL、Redis、Kafka 三路输出不承诺原子提交，通过稳定 decisionId 幂等和补偿收敛。
- 配额判断使用近实时计数，账单使用不可变账本，两者最终对账。

## 9. 高可用与降级

| 故障                 | 目标行为                                           |
| -------------------- | -------------------------------------------------- |
| 控制面不可用         | 数据面继续使用最后稳定 RuntimeProfile              |
| MySQL 短时不可用     | 禁止新管理写入；在线决策不依赖实时 MySQL           |
| Redis Feature 不可用 | 按场景执行 VERIFY_ONLY/FAIL_OPEN/FAIL_CLOSED       |
| Kafka 不可用         | 同步响应按策略继续；事实进入本地有界缓冲或失败告警 |
| 规则快照加载失败     | 保持旧版本，不切换空快照                           |
| 单租户流量异常       | 租户限流/熔断，不拖垮共享池                        |
| 单 Sink 失败         | 标记 DELIVERY_PARTIAL 并异步补偿                   |

## 10. 关键技术决策

- ADR-001：V1.0 控制面采用模块化单体。
- ADR-002：TenantContext 必须由受信任入口生成。
- ADR-003：运行配置通过版本化快照和 Kafka 发布。
- ADR-004：标准租户共享 Schema，ResourceRoute 支持专属资源。
- ADR-005：同步决策服务与 Flink 流式检测分离。
- ADR-010：采用分层前沿技术栈，控制面/在线面使用 Java 25，Flink 使用 Java 17，事件契约使用 OpenAPI/AsyncAPI/Protobuf。

## 11. 前沿技术架构落地边界

### 11.1 控制面与在线决策面

- 控制面继续保持模块化单体，不因采用 Spring Boot 4.1 就提前拆成微服务。
- 在线决策服务单独部署，使用本地不可变快照、Redis 在线特征和 Kafka 事实发布。
- Java 25 的虚拟线程只用于有界的外部适配器和后台 I/O；规则计算、序列化和缓存访问保持可观测、有界和可压测。

### 11.2 流式与分析面

- Flink 2.3 负责事件时间、CEP、状态和实时事实，不直接查询控制面 MySQL。
- Kafka 4.3 KRaft 负责事件、决策事实、用量和补偿消息；Schema Registry 负责兼容性门禁。
- ClickHouse 只接收经过治理的事实投影，用于看板、规则效果、租户用量和运营分析。
- S3/Paimon 保存原始事件、快照、审计归档和可重放数据；删除任务必须按租户和合规策略执行。

### 11.3 工作流与治理面

- Temporal 承担开通、计量结算、通知重试、数据导出和支持会话等长流程。
- 发布状态机仍由领域服务控制，Temporal 只负责耐久执行和重试，不拥有规则事实。
- OpenTelemetry SDK + Collector 统一采集 traces、metrics、logs，后端可替换，不在业务代码中绑定 Jaeger。

### 11.4 必做 PoC

1. Java 25 + Spring Boot 4.1 与现有依赖、MyBatis-Plus、Redis 客户端和 Native/容器运行时兼容性。
2. Flink 2.3 + Java 17 + Kafka Connector 5.x 的 CEP、Savepoint、序列化和生产镜像。
3. CEL 与 Aviator 双执行的命中结果、延迟、异常和解释一致性。
4. Kafka 4.3 KRaft 的升级、分区扩容、Schema 兼容和跨可用区恢复。
5. ClickHouse 投影查询与 MySQL 权威事实对账，验证租户过滤和迟到数据修订。
6. Temporal 工作流版本升级、幂等副作用和故障恢复。

## 12. 核心对象与权威写入关系

架构中所有关键对象都必须有唯一的权威写入方。其他模块只能通过 API、事件或只读投影使用数据，禁止跨模块直接修改业务表。

| 对象                | 权威模块                     | 主要存储                   | 其他模块的使用方式                           |
| ------------------- | ---------------------------- | -------------------------- | -------------------------------------------- |
| `TenantContext`     | `tenant-iam`                 | MySQL                      | Gateway 鉴权后生成可信上下文                 |
| `ResourceRoute`     | `tenant-iam` / `application` | MySQL + Redis              | Gateway、Online Decision、Flink 读取路由快照 |
| `Strategy` / `Rule` | `strategy`                   | MySQL                      | 通过 Release 编译为运行时快照                |
| `RuntimeProfile`    | `release`                    | MySQL + 对象存储 + Redis   | Online Decision、Flink 只读加载              |
| `DecisionRequest`   | Online Decision              | 请求日志/追踪              | 以 `decisionId` 贯穿全链路                   |
| `DecisionFact`      | Fact Writer                  | MySQL + ClickHouse         | Online Decision/Flink 通过事件发布           |
| `RuleHit`           | Risk Ops                     | MySQL + ClickHouse         | 命中、处置、复核使用                         |
| `UsageEvent`        | Metering & Billing           | Kafka + MySQL + ClickHouse | 计量、配额、账单使用                         |
| `WebhookDelivery`   | Notification Support         | MySQL + Kafka              | Temporal/Worker 执行投递与重试               |

核心约束如下：

1. MySQL 保存控制面和需要事务语义的事实；ClickHouse、Paimon、对象存储均为分析或归档投影，不反向成为在线决策的权威源。
2. Redis 保存缓存、限流、短期幂等和热状态；缓存丢失后必须能够从权威源或快照重新构建。
3. Flink 不直接查询控制面 MySQL，不在处理事件时依赖同步 RPC；策略、租户和路由以不可变快照形式进入数据面。
4. 所有事实事件携带 `tenantId`、`workspaceId`、`appId`、`environment`、`decisionId`、`eventId`、`schemaVersion` 和 `occurredAt`。
5. 同一事实的多次投递通过唯一键和幂等消费者收敛，不能依赖“消息只消费一次”。

## 13. 核心请求与事件状态机

### 13.1 在线决策状态机

在线决策的执行顺序固定为“身份边界 -> 版本边界 -> 特征读取 -> 规则执行 -> 事实发布”。任何业务规则都不能绕过前置边界校验。

```mermaid
stateDiagram-v2
    [*] --> RECEIVED
    RECEIVED --> AUTHORIZED: 校验 TenantContext
    AUTHORIZED --> IDEMPOTENCY_CHECKED: 检查 decisionId/requestId
    AUTHORIZED --> REJECTED: 鉴权或租户边界失败
    IDEMPOTENCY_CHECKED --> RESPONDED: 已存在且结果完整
    IDEMPOTENCY_CHECKED --> SNAPSHOT_READY: 加载 RuntimeProfile
    SNAPSHOT_READY --> FEATURES_READY: 读取特征快照
    SNAPSHOT_READY --> DEGRADED: 快照不可用且允许降级
    FEATURES_READY --> EVALUATED: 执行编译后的规则 IR
    EVALUATED --> RESPONDED: 生成 DecisionResponse
    EVALUATED --> FAILED: 执行异常
    RESPONDED --> FACT_PUBLISHED: Kafka ACK 或 Outbox 落盘
    RESPONDED --> DEGRADED: 事实链路不可用且命中降级策略
    FACT_PUBLISHED --> [*]
    REJECTED --> [*]
    DEGRADED --> [*]
    FAILED --> [*]
```

状态语义：

| 状态                  | 语义                               | 可重试性                 |
| --------------------- | ---------------------------------- | ------------------------ |
| `RECEIVED`            | 已接收请求，尚未建立可信上下文     | 可重试                   |
| `AUTHORIZED`          | 已完成租户、应用、环境和权限校验   | 不重复执行授权副作用     |
| `IDEMPOTENCY_CHECKED` | 已判断是否为重复请求               | 使用原结果返回           |
| `SNAPSHOT_READY`      | 已确定唯一运行时快照版本           | 快照版本不可漂移         |
| `FEATURES_READY`      | 特征读取完成，包含新鲜度和缺失标记 | 按特征策略重试或降级     |
| `EVALUATED`           | 规则执行完成，形成可解释结果       | 规则执行不产生外部副作用 |
| `FACT_PUBLISHED`      | 决策事实已进入可靠事件链路         | 消费端幂等收敛           |
| `DEGRADED`            | 按租户配置返回受控降级结果         | 必须记录原因和指标       |

在线接口只有在 `DecisionResponse` 生成后才返回业务结果；事实发布失败时，默认返回可识别的 `503`，只有显式配置的降级策略才允许返回降级结果。不能出现“接口返回成功但事实永久丢失”的隐式成功。

### 13.2 流式事件状态机

```mermaid
flowchart LR
    A[Producer] --> B[Ingest Gateway]
    B --> C{Schema/Auth}
    C -- reject --> D[Reject Topic]
    C -- accept --> E[Kafka Ingest Topic]
    E --> F[Flink Validate/Enrich]
    F --> G[Keyed State + Timer]
    G --> H[Rule Evaluation]
    H --> I[Decision Fact Topic]
    I --> J[Fact Writer]
    I --> K[Risk Ops]
    I --> L[Metering]
    J --> M[MySQL Fact]
    J --> N[ClickHouse Projection]
    F -- poison event --> O[DLQ]
```

Flink 负责窗口、状态、时间语义和高吞吐计算；在线服务负责低延迟单次决策；Fact Writer 负责把两条执行路径产生的事实收敛到统一事实模型。

## 14. 事件主题与消费责任

事件主题采用“业务域.动作.版本”命名，版本升级通过新主题或兼容 schema 完成，不覆盖旧事件语义。

| Topic                           | 生产者                         | 主要消费者                      | 分区键                  | 幂等键         |
| ------------------------------- | ------------------------------ | ------------------------------- | ----------------------- | -------------- |
| `risk.event.ingest.v1`          | Ingest Gateway                 | Flink Jobs                      | `tenantId + subjectId`  | `eventId`      |
| `risk.config.release.v1`        | Release Outbox                 | Config Distributor、Flink       | `tenantId + appId`      | `releaseId`    |
| `risk.decision.fact.v1`         | Online Decision、Flink         | Fact Writer、Risk Ops、Metering | `tenantId + subjectId`  | `decisionId`   |
| `risk.usage.event.v1`           | Fact Writer                    | Metering、Analytics             | `tenantId + appId`      | `usageEventId` |
| `risk.notification.delivery.v1` | Risk Ops、Notification Support | Temporal Worker                 | `tenantId + deliveryId` | `deliveryId`   |
| `risk.replay.request.v1`        | Risk Ops                       | Replay Worker/Flink             | `tenantId + replayId`   | `replayId`     |
| `risk.*.dlq.v1`                 | 各失败消费者                   | DLQ Operator                    | 原分区键                | 原事件 ID      |

消费组按职责隔离，禁止一个消费组同时承担事实落库、通知投递和计量扣费。每个消费者必须具备：

1. 先幂等再产生副作用，数据库唯一键是最终防线。
2. 可配置重试次数、退避间隔和最大处理时长。
3. 超过重试阈值后进入 DLQ，并保留原始 payload、失败原因和首次失败时间。
4. 支持按 `tenantId`、`eventId`、`decisionId` 定位、重放和审计。

## 15. 租户路由与资源隔离逻辑

请求进入 Gateway 后，先从可信认证信息构造 `TenantContext`，再根据 `ResourceRoute` 选择资源池。客户端传入的租户字段只作为业务参数，不能覆盖认证上下文。

```mermaid
flowchart TD
    A[Token/API Key/mTLS] --> B[Build TenantContext]
    B --> C[Load Route Snapshot]
    C --> D{Isolation Level}
    D -->|SHARED| E[Shared Online/Flink Pool]
    D -->|ENHANCED| F[Dedicated Partition/Quota]
    D -->|DEDICATED| G[Dedicated Runtime/Topic/State]
    E --> H[Route by tenantId + appId]
    F --> H
    G --> H
    H --> I[Execute and Emit Tenant-scoped Facts]
```

资源隔离分三级：

| 级别        | 适用场景                  | 隔离方式                                                    |
| ----------- | ------------------------- | ----------------------------------------------------------- |
| `SHARED`    | 默认租户                  | 逻辑隔离、分区键、配额和限流                                |
| `ENHANCED`  | 高吞吐或高优先级租户      | 独立 Kafka 分区配额、独立 Flink slot group、独立 Redis 前缀 |
| `DEDICATED` | 合规、专属 SLA 或超大租户 | 独立 Topic/Runtime/State/Redis，必要时独立数据库            |

租户迁移必须是可回滚流程：`PREPARE -> SNAPSHOT_COPY -> DUAL_READ -> DUAL_WRITE -> CUTOVER -> OBSERVE -> COMPLETE`。切换期间以 `routeVersion` 做 fencing，旧路由发现版本过期后拒绝写入，避免同一租户出现双主事实。

## 16. 故障、重试与补偿矩阵

| 故障点                  | 在线行为                                       | 异步行为                                 | 补偿与告警                          |
| ----------------------- | ---------------------------------------------- | ---------------------------------------- | ----------------------------------- |
| 鉴权服务不可用          | 使用短期有效密钥缓存；超时拒绝新请求           | 拒绝未建立可信上下文的事件               | 告警并记录租户维度失败率            |
| Runtime Snapshot 不可用 | 使用上一版本或按策略返回降级；禁止临时查 MySQL | Flink 暂停受影响租户分区或进入重试       | Snapshot Distributor 重试并触发回滚 |
| Redis 特征读取失败      | 按特征新鲜度策略降级，不把空值当正常值         | Flink 使用状态后端/上一次有效值          | 记录 `feature_degraded` 指标        |
| Kafka 不可写            | 默认 `503`；已落 Outbox 的请求异步补发         | 暂停 checkpoint/消费提交，避免确认丢失   | 监控 lag、Outbox backlog 和 DLQ     |
| MySQL 事实写入失败      | Kafka 保留事件，接口不承诺事实已落库           | Fact Writer 重试，超过阈值告警           | 通过事件重放修复投影                |
| ClickHouse 不可用       | 不影响在线结果和 MySQL 事实                    | 暂停分析投影消费，保留 Kafka offset      | 恢复后按 offset 补投影              |
| Webhook/外部通知失败    | 不阻塞决策响应                                 | Temporal 管理退避、超时、熔断和人工重试  | 持久化 delivery 状态和最终失败原因  |
| Flink Job 重启          | 依赖 checkpoint/savepoint 恢复状态             | Kafka offset 与状态一致恢复              | 校验 checkpoint、watermark 和重复率 |
| 跨租户访问              | 直接拒绝，不进入业务执行                       | 事件进入 reject topic，不进入 Flink 状态 | 安全审计，必要时冻结调用方          |

重试只适用于瞬态故障；参数错误、权限失败、schema 不兼容、租户越界等确定性失败必须快速失败，不能通过无限重试掩盖问题。

## 17. 架构验收门槛

进入正式开发和灰度前，至少完成以下验收：

1. 租户边界：任何 API、Topic、Redis Key、Flink Key、数据库查询都带有可验证的租户范围。
2. 版本一致性：同一 `decisionId` 能定位 `releaseId`、`runtimeProfileVersion`、规则版本和特征时间点。
3. 幂等一致性：重复请求、重复 Kafka 投递、消费者重启和重放均不会重复扣费、通知或生成事实。
4. 发布回滚：新快照加载失败、编译失败、灰度指标超阈值时可自动停止并回滚到上一版本。
5. 故障降级：Redis、Kafka、MySQL、ClickHouse、Webhook 分别有明确的用户响应、重试和告警行为。
6. 可观测性：以 `traceId`、`decisionId`、`eventId`、`tenantId` 串起 Gateway、Online Decision、Flink 和各消费组。
7. 数据投影：MySQL 事实、ClickHouse 分析和对象存储归档可以通过事件 ID 对账，分析存储不可反向影响在线决策。
8. 性能容量：分别验证在线 P95/P99、Flink 端到端延迟、Kafka lag、快照加载耗时和 DLQ 处理能力。

这组门槛是后续开发拆分的主线：先实现边界、快照、幂等、事件和可观测性，再扩展规则能力、分析能力和高级运营能力。
