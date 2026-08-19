# 项目目录与模块架构

> 版本：v0.1 评审稿  
> 适用范围：RiskFlow V1 控制面、在线决策面、Flink 数据面、异步工作器和前端

## 1. 目录划分原则

1. 先按运行边界划分模块，再按业务领域划分包，避免按 `controller/service/mapper` 横向堆叠整个系统。
2. 控制面保持模块化单体，领域模块在同一个进程内运行，通过应用服务和领域事件协作；只有明确的性能、隔离或发布需求才拆成独立部署单元。
3. 在线决策、Flink 作业和异步工作器独立于控制面部署，但共享稳定的契约、快照格式和事实模型。
4. `contracts` 只存跨模块契约，不放数据库 Mapper、Spring Bean、Redis 客户端或具体业务实现。
5. `common` 只保留无状态、可复用的基础能力；任何带业务归属的数据访问和外部副作用都必须回到所属模块。
6. 文档、SQL、脚本和部署文件独立于源码，当前 Demo 与目标 SaaS 资料分开维护。

## 2. 当前代码结构

当前 Demo 已在 Phase 0 完成第一轮迁移，保留“当前实现”语义但不再保留旧的平铺源码目录：

```text
flink-risk-control/
├── pom.xml                         Maven 聚合入口
├── contracts/                      事件和风险结果契约
├── libs/
│   ├── riskflow-decision-kernel/   规则执行核心
│   └── riskflow-platform-kernel/   Redis 和平台基础能力
├── streaming/
│   ├── riskflow-streaming-common/  Kafka/Flink 适配
│   └── riskflow-flink-job/         Flink Job
├── services/riskflow-control/     Spring Boot 控制面
├── frontend/                       React 管理前端
└── docs/                           产品、技术、部署、SQL 和脚本

services/riskflow-control/src/main/java/com/qinyadan/risk/control/
       ├── config/
       ├── controller/
       ├── entity/
       ├── mapper/
       └── service/
```

当前代码与目标架构的主要差异：

| 当前模块                              | 当前职责                        | 目标归属                       | 处理方式                                      |
| ------------------------------------- | ------------------------------- | ------------------------------ | --------------------------------------------- |
| `contracts`                           | 事件 DTO、RiskResult、RiskLevel | `riskflow-contracts`           | 已完成第一轮契约拆分                          |
| `libs/riskflow-decision-kernel`       | 规则执行和规则模型              | `riskflow-decision-kernel`     | 已完成第一轮无状态内核拆分                    |
| `streaming/riskflow-streaming-common` | Kafka/Flink 反序列化            | `riskflow-streaming-common`    | 已完成流处理适配拆分                          |
| `libs/riskflow-platform-kernel`       | Redis 连接和结果写入            | `riskflow-platform-kernel`     | 后续继续按副作用迁移                          |
| `streaming/riskflow-flink-job/cep`    | CEP 规则处理                    | `riskflow-flink-job`           | 已迁移，后续按 source/process/state/sink 重组 |
| `streaming/riskflow-flink-job/sink`   | 多路结果写入                    | Fact Writer、Projection Worker | Phase 5 迁移为 Worker 事件消费                |
| `services/riskflow-control`           | 规则、结果、统计 API            | `riskflow-control`             | 已迁移，后续按领域拆分控制面                  |
| `frontend`                            | 管理后台                        | `riskflow-console`             | 按页面域和 API client 组织                    |

## 3. V1 目标目录结构

V1 采用少量可独立部署单元，不把每个领域都拆成微服务：

```text
flink-risk-control/
├── pom.xml
├── contracts/                      跨进程 API、事件和 Schema
│   ├── openapi/                    对外 REST OpenAPI 3.1
│   ├── asyncapi/                   Kafka/异步事件 AsyncAPI 3.0
│   ├── proto/                      内部 gRPC Protobuf
│   └── json-schema/                请求、事件和配置 Schema
├── libs/
│   ├── riskflow-platform-kernel/   TenantContext、错误码、ID、时间和幂等抽象
│   ├── riskflow-decision-kernel/   规则 IR、编译、执行、解释和版本校验
│   └── riskflow-test-kit/          契约、租户隔离、事件构造和测试夹具
├── services/
│   ├── riskflow-control/            控制面模块化单体
│   ├── riskflow-online/             在线同步决策服务
│   ├── riskflow-config-distributor/ 配置快照分发服务
│   ├── riskflow-worker/             Outbox、事实、通知、计量和重试工作器
│   └── riskflow-analytics/          ClickHouse/Paimon 投影和查询服务
├── streaming/
│   ├── riskflow-streaming-common/  Flink Source、Serde、Key、State 抽象
│   └── riskflow-flink-job/          Flink Job、CEP、窗口、状态和 Sink
├── frontend/
│   └── riskflow-console/            管理控制台
├── infra/
│   ├── docker/                      本地依赖编排
│   ├── k8s/                         Kubernetes、Gateway API、配置和策略
│   ├── observability/               OTel Collector、告警和 Dashboard
│   └── environments/                dev/staging/prod 参数模板
├── db/
│   ├── migrations/                  Flyway/Liquibase 版本迁移
│   ├── seed/                        环境初始化和演示数据
│   └── archive/                     历史 SQL，仅供迁移参考
├── scripts/
│   ├── local/                       本地启动、停止和事件模拟
│   ├── migration/                   数据迁移和双写切换
│   └── operations/                  回放、对账和运维操作
└── docs/
    ├── product-prd/
    ├── technical-design/
    ├── docker/                      历史本地编排兼容入口
    ├── scripts/                     当前兼容入口，逐步迁移至 scripts/local
    └── sql/                         历史 SQL 兼容副本，权威入口已迁移至 db/
```

`infra/docker` 与 `db/` 已成为本地编排和数据库权威入口；`docs/docker`、`docs/sql` 仅保留历史兼容说明。`docs/scripts` 后续迁移至 `scripts/local`。

## 4. 控制面模块目录

`services/riskflow-control` 是 V1 的模块化单体，推荐按领域划分：

```text
services/riskflow-control/src/main/java/com/qinyadan/risk/control/
├── bootstrap/                       启动、配置、组件装配
├── shared/                          控制面内部共享值对象和异常
├── identity/                        登录、Token、API Key、支持会话
├── tenant/                          租户、Workspace、Environment、ResourceRoute
├── application/                     应用注册、数据源和接入凭证
├── entitlement/                     套餐、权益、配额和限流策略
├── strategy/                        策略、规则、特征和规则校验
├── release/                         编译、快照、审批、灰度和回滚
├── riskops/                         命中记录、处置、复核和 Case
├── metering/                        用量事件、账本、对账和计费协作
├── notification/                    Webhook、通知模板和投递策略
├── audit/                           审计、操作日志和数据访问记录
└── interfaces/
    ├── rest/                        OpenAPI Controller、DTO、Assembler
    ├── grpc/                        内部 gRPC Adapter
    └── event/                       Outbox Producer、事件订阅入口
```

每个领域内部采用一致的四层结构：

```text
<domain>/
├── api/                             对其他领域暴露的应用服务接口
├── application/                     Command、Query、事务编排
├── domain/                          Entity、ValueObject、DomainService、Policy
└── infrastructure/                 Repository、MySQL、Redis、Kafka Adapter
```

领域之间只能依赖对方的 `api` 或发布的领域事件，不能依赖对方的 `domain` 和 `infrastructure`。查询模型可以单独放在 `query/`，但查询模型不得反向修改权威领域数据。

## 5. 在线决策与流处理目录

### 5.1 在线决策服务

```text
services/riskflow-online/src/main/java/com/qinyadan/risk/online/
├── bootstrap/
├── context/                          TenantContext、TraceContext、DecisionContext
├── api/                               REST/gRPC 请求和响应模型
├── application/                      决策编排、幂等和超时控制
├── feature/                           特征读取、缺失、新鲜度和降级
├── runtime/                           RuntimeProfile 加载和版本 fencing
├── decision/                          Decision Kernel 调用和解释结果
├── fact/                              DecisionFact 构造和发布
├── infrastructure/                   Redis、Kafka、Snapshot、RateLimit Adapter
└── observability/                    指标、日志和 Trace 埋点
```

在线服务不放规则管理 CRUD、不直接修改控制面配置表，也不承担 Flink 长周期状态。

### 5.2 Flink 数据面

```text
streaming/riskflow-flink-job/src/main/java/com/qinyadan/risk/streaming/
├── job/                               Job 入口和作业组装
├── source/                            Kafka Source、Schema、反序列化
├── routing/                           Tenant/Subject Key 和资源路由
├── process/                           校验、富化、规则计算和窗口处理
├── cep/                               CEP Pattern 和事件序列匹配
├── state/                             Keyed State、Broadcast State、TTL
├── timer/                             Event Time、Watermark、Timer
├── sink/                              Fact、DLQ、Usage 和 Projection Sink
├── checkpoint/                        Checkpoint、Savepoint、恢复策略
└── config/                            Job 参数和运行时配置
```

Flink 依赖 `contracts`、`riskflow-streaming-common` 和 `riskflow-decision-kernel`；不得依赖 `riskflow-control` 的 Spring、Mapper 或 Web 层。

## 6. 前端目录结构

```text
frontend/riskflow-console/src/
├── app/                               路由、权限、Provider、全局配置
├── pages/                             按产品页面域组织
│   ├── dashboard/
│   ├── strategies/
│   ├── releases/
│   ├── risk-ops/
│   ├── tenants/
│   └── billing/
├── features/                          可复用业务能力组件
├── components/                        与业务无关的 UI 组件
├── api/                                OpenAPI Client 和错误处理
├── stores/                             会话、租户上下文和页面状态
├── hooks/
├── styles/
└── types/                              契约生成类型，禁止手写重复模型
```

前端所有请求必须从当前租户上下文派生，不能由页面自由拼接 `tenantId`；类型优先从 OpenAPI 生成，避免前后端字段漂移。

## 7. 模块依赖方向

```mermaid
flowchart LR
    Contracts[contracts] --> Control[riskflow-control]
    Contracts --> Online[riskflow-online]
    Contracts --> Streaming[riskflow-flink-job]
    Contracts --> Worker[riskflow-worker]
    Platform[riskflow-platform-kernel] --> Control
    Platform --> Online
    Platform --> Streaming
    Decision[riskflow-decision-kernel] --> Online
    Decision --> Streaming
    StreamCommon[riskflow-streaming-common] --> Streaming
    Control --> Distributor[config-distributor]
    Online --> Worker
    Streaming --> Worker
    Worker --> Analytics[riskflow-analytics]
```

依赖规则：

| 模块                 | 可以依赖                                     | 禁止依赖                                       |
| -------------------- | -------------------------------------------- | ---------------------------------------------- |
| `contracts`          | Protobuf、JSON Schema、基础类型              | Spring、MyBatis、Redis、Kafka 客户端、业务实现 |
| `platform-kernel`    | 日志、ID、时间、错误码抽象                   | 具体领域和数据库                               |
| `decision-kernel`    | 编译器、规则 IR、纯函数运行时                | Web、MySQL、Redis、Kafka                       |
| `riskflow-control`   | contracts、platform-kernel、基础设施 Adapter | online 内部包、Flink Job 内部包                |
| `riskflow-online`    | contracts、platform-kernel、decision-kernel  | 控制面 Mapper、Flink State                     |
| `riskflow-flink-job` | contracts、streaming-common、decision-kernel | Spring Boot 控制面、控制面数据库               |
| `riskflow-worker`    | contracts、platform-kernel                   | 页面代码、Flink 运行时内部状态                 |

## 8. 迁移顺序

目录调整按以下顺序进行，每一步都保持旧模块可以构建和运行：

1. 建立 `contracts`，先迁移 `Event`、`RiskResult`、错误码、Topic 和 Schema，不改变业务行为。
2. 从 `flink-risk-common/rule` 提取无状态 `decision-kernel`，在线和 Flink 通过同一执行核心进行双跑比对。
3. 将 `flink-risk-web` 内部按 `identity/tenant/strategy/release/riskops` 重组，先仍打包为一个 Web 应用。
4. 从 `flink-risk-job` 提取 `streaming-common`，再按 Source、Process、State、Sink 重组 Flink Job。
5. 将事实落库、通知、计量和重试从 Flink Sink 中迁移到 `riskflow-worker`，Flink 只发布标准事实事件。
6. 引入 `riskflow-online`，先承接单一同步决策场景，再逐步接入统一快照、特征和幂等链路。
7. 最后迁移 `docs` 下的 SQL、脚本和 Docker 兼容入口到 `db/`、`scripts/`、`infra/`，完成目录切换后再清理旧路径。

## 9. 目录验收标准

1. 每个运行模块有唯一职责、唯一启动入口和独立配置边界。
2. 跨进程使用的对象都能在 `contracts` 找到版本化定义。
3. 任何模块不能通过依赖对方 Mapper、Entity 或数据库表实现跨域调用。
4. Flink、在线服务和 Worker 均可独立发布、回滚和扩缩容。
5. `common` 不再新增领域业务代码；新增能力必须先确认归属模块。
6. 当前 Demo 路径和目标 SaaS 路径在文档中明确标注，不因目录迁移导致本地启动命令失效。
