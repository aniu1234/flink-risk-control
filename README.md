# RiskFlow 实时风控 SaaS 平台

<p align="center">
  <a href="https://flink.apache.org/"><img src="https://img.shields.io/badge/Apache%20Flink-2.2.1-E6526C?logo=apacheflink" alt="Apache Flink 2.2.1"></a>
  <a href="https://spring.io/projects/spring-boot"><img src="https://img.shields.io/badge/Spring%20Boot-3.2-6DB33F?logo=springboot" alt="Spring Boot 3.2"></a>
  <a href="https://react.dev/"><img src="https://img.shields.io/badge/React-18.3-61DAFB?logo=react" alt="React 18.3"></a>
  <a href="https://kafka.apache.org/"><img src="https://img.shields.io/badge/Kafka-KRaft-231F20?logo=apachekafka" alt="Kafka KRaft"></a>
  <a href="https://redis.io/"><img src="https://img.shields.io/badge/Redis-Redisson-DC382D?logo=redis" alt="Redis with Redisson"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-MIT-blue.svg" alt="MIT License"></a>
</p>

RiskFlow 是面向多租户业务的实时风险决策平台。它将事件接入、同步决策、Flink 流式判定、规则发布、风险运营、配额计量和租户生命周期拆分为独立运行边界，并使用版本化契约连接控制面与数据面。

当前仓库处于 V1.0 持续开发阶段，不是单体 Demo。所有实现状态以 [研发执行计划](docs/DEVELOPMENT_PLAN.md) 为唯一看板，产品和目标架构分别以 [产品 PRD](docs/product-prd/README.md) 与 [技术方案](docs/technical-design/README.md) 为准。

## 平台能力

| 领域           | 当前能力                                                                        | 状态                        |
| -------------- | ------------------------------------------------------------------------------- | --------------------------- |
| 身份与租户     | 可信身份交换、Access/Refresh Token、四级 Scope、RBAC、服务端菜单、MFA、账户恢复 | `implemented`               |
| 租户管理       | 试用入驻、生产上线编排、租户暂停/恢复/注销 Saga、资源路由                       | `implemented / in progress` |
| 事件与决策     | 可信事件信封、幂等接入、在线特征、超时降级、同步 Decision API                   | `implemented`               |
| 规则与发布     | Aviator 规则内核、不可变运行快照、PREPARE/ACTIVATE、组件 ACK                    | `implemented / in progress` |
| 流式计算       | Kafka Source、Flink CEP、租户 Key、广播规则、事实输出                           | `implemented / in progress` |
| 事实与计量     | DecisionFact、Outbox/Inbox、用量账本、权益与 Redis 配额                         | `implemented / in progress` |
| 风险运营       | 决策检索、命中解释、人工反馈、业务处置、案件状态机、标签和控制台工作台          | `in progress`               |
| 分析与可靠输出 | ClickHouse 投影、租户汇总 API；Webhook、通知、DLQ 管理界面                      | `partial / planned`         |
| 交付运维       | Docker Compose、Kafka 初始化、Helm Chart、数据库迁移和回滚说明                  | `implemented / in progress` |

`implemented` 只表示代码和对应交付物已经存在；是否通过当前迭代验收，必须查看 [任务级验收记录](docs/verification/) 和开发计划状态。

## 系统架构

```mermaid
flowchart LR
    Client[业务系统 / SDK] --> Control[RiskFlow Control]
    Client --> Online[RiskFlow Online]
    Console[React Console] --> Control

    Control --> MySQL[(MySQL 8)]
    Control --> Redis[(Redis / Redisson)]
    Control --> Temporal[Temporal]
    Control --> Outbox[Transactional Outbox]

    Online --> Redis
    Online --> Kernel[Decision Kernel]
    Online --> Kafka[(Kafka KRaft)]

    Outbox --> Kafka
    Kafka --> Distributor[Config Distributor]
    Kafka --> Flink[Flink Job / CEP]
    Kafka --> Worker[Async Worker]
    Kafka --> Analytics[Analytics]

    Distributor --> Online
    Distributor --> Flink
    Flink --> Kafka
    Worker --> MySQL
    Analytics --> ClickHouse[(ClickHouse)]
    Temporal --> Worker
```

### 核心链路

1. **在线决策**：应用凭证解析可信 Scope，Redisson 提供请求幂等和热特征，Decision Kernel 执行无状态规则并发布 `DecisionFact`。
2. **事件与流式判定**：Control 校验版本化事件信封并通过 Outbox 投递 Kafka，Flink 按租户主体 Key 执行 CEP 与规则计算。
3. **规则发布**：Control 创建不可变快照，Config Distributor 使用 `PREPARE -> ACTIVATE` 协议分发，Online 与 Flink 回传组件 ACK。
4. **事实和运营**：Worker 使用 Inbox 去重后写入决策事实、命中和用量；风险运营模块在不可变事实之上维护反馈、处置和案件状态。
5. **租户生命周期**：Control 发起 Temporal Saga，Worker 执行资源动作；失败步骤保留状态并按逆序补偿。

## 技术基线

| 层级        | 当前选型                                                           |
| ----------- | ------------------------------------------------------------------ |
| Java 运行时 | Java 17                                                            |
| 控制面      | Spring Boot 3.2、MyBatis Plus、MySQL Connector/J                   |
| 流处理      | Apache Flink 2.2.1、Flink CEP、Flink Kafka Connector               |
| 规则执行    | Aviator 5.4.3，无状态 Decision Kernel                              |
| 消息与缓存  | Kafka KRaft、Kafka SDK、Redis、Redisson 4.4                        |
| 工作流      | Temporal Java SDK 1.37                                             |
| 分析存储    | ClickHouse、ClickHouse JDBC 0.9.8                                  |
| 前端        | React 18.3、TypeScript 5.5、Vite 8、Ant Design 5、TanStack Query 5 |
| 契约        | OpenAPI 3.1、AsyncAPI 3.0、JSON Schema、Java Contracts             |
| 部署        | Docker Compose、Helm、Kubernetes Gateway API                       |

目标演进基线是控制面 Java 25 + Spring Boot 4.1、数据面 Flink 2.3。该升级仍属于 `planned`，必须先完成兼容性 PoC 和回滚方案，当前代码默认使用 Java 17。

## 仓库结构

```text
flink-risk-control/
├── contracts/                         OpenAPI、AsyncAPI、JSON Schema 和跨模块 Java 契约
├── db/                                MySQL Schema、初始化、迁移、回滚、fixture 和验收记录
├── docs/                              产品、技术、计划、指南和任务验收文档
├── frontend/                          React 前端工作区
│   └── apps/platform-console/         独立平台租户管理控制台
├── infra/                             Docker、Kafka、ClickHouse 和 Helm 编排
├── libs/
│   ├── riskflow-decision-kernel/       无状态规则编译与执行内核
│   └── riskflow-platform-kernel/       ID、TenantContext、Redis 等平台能力
├── scripts/                           基础设施与交付脚本
├── services/
│   ├── riskflow-control/               SaaS 控制面模块化单体
│   ├── riskflow-config-distributor/    运行快照分发与 ACK 协调
│   ├── riskflow-online/                低延迟同步决策服务
│   ├── riskflow-worker/                事实、计量、工作流和异步任务
│   └── riskflow-analytics/             ClickHouse 投影与查询服务
└── streaming/
    ├── riskflow-streaming-common/      流式共享类型和工具
    └── riskflow-flink-job/             Kafka、CEP、状态、定时器和 Sink 作业
```

依赖方向与代码规范由 [AGENTS.md](AGENTS.md) 约束。Control、Online 和 Flink 必须独立部署，业务域不得直接创建中间件客户端，跨模块对象必须进入 `contracts`。

## 快速开始

### 1. 环境要求

- JDK 17
- Maven 3.8+
- Node.js 20+ 与 npm
- Docker 与 Docker Compose

### 2. 启动本地依赖

```bash
docker compose \
  --env-file infra/docker/.env.example \
  -f infra/docker/compose.yaml \
  up -d
```

Compose 提供 MySQL、Redis、Kafka KRaft、ClickHouse、Kafka UI 和 Adminer，并将 `db/init/` 挂载为空库初始化入口。Kafka Topic 可单独幂等初始化：

```bash
bash infra/kafka/init-topics.sh
```

也可以运行隔离基础设施 Smoke。该脚本默认在验证完成后清理容器与卷：

```bash
bash scripts/infra-smoke.sh
```

### 3. 构建后端

```bash
mvn test
```

只构建控制面及其依赖：

```bash
mvn -pl services/riskflow-control -am package
```

启动控制面前，先安装聚合依赖，再从模块运行 Spring Boot：

```bash
mvn -DskipTests install
mvn -f services/riskflow-control/pom.xml spring-boot:run
```

Online、Worker、Config Distributor 和 Analytics 使用相同方式从各自 `pom.xml` 启动。服务所需数据库、Redis、Kafka、Temporal 和密钥配置以模块 `application.yml` 及环境变量为准。

### 4. 启动前端

```bash
cd frontend
npm install
npm run generate:api
npm run dev
```

租户控制台默认运行在 `http://localhost:3000`。平台租户中心独立运行：

```bash
cd frontend
npm run dev:platform
```

平台租户中心默认运行在 `http://localhost:3100`，只调用 `/api/v1/platform/**` 管理接口。

前端 DTO 由 OpenAPI 生成，禁止手工复制服务端契约。完整前端交付门禁：

```bash
npm run check
```

### 5. 构建 Flink Job

```bash
mvn -pl streaming/riskflow-flink-job -am package
```

本地调试、集群提交和兼容运行时说明见 [Flink 架构说明](docs/ARCHITECTURE.md) 与 [部署说明](docs/DEPLOY.md)。

## 数据库

数据库唯一权威入口是 [`db/`](db/README.md)：

| 路径                                             | 用途                       |
| ------------------------------------------------ | -------------------------- |
| `db/schema/riskflow_saas_mysql8_full_schema.sql` | V1 SaaS 完整 MySQL 8 模型  |
| `db/init/`                                       | 仅用于空数据库顺序初始化   |
| `db/migrations/`                                 | 已有数据库增量升级         |
| `db/rollback/`                                   | 回滚脚本和说明             |
| `db/fixtures/`                                   | 显式导入的任务验收数据     |
| `db/verification/`                               | 初始化、迁移和回滚演练记录 |

已有数据库禁止重新执行 `db/init/`。Schema 变更必须同时提供正向迁移、回滚说明、数据兼容策略，并同步完整 Schema。

## API 与事件契约

| 契约                | 入口                                                                                           |
| ------------------- | ---------------------------------------------------------------------------------------------- |
| Control API         | [`contracts/openapi/riskflow-control.yaml`](contracts/openapi/riskflow-control.yaml)           |
| Risk Operations API | [`contracts/openapi/riskflow-operations.yaml`](contracts/openapi/riskflow-operations.yaml)     |
| Entitlements API    | [`contracts/openapi/riskflow-entitlements.yaml`](contracts/openapi/riskflow-entitlements.yaml) |
| Internal API        | [`contracts/openapi/riskflow-internal.yaml`](contracts/openapi/riskflow-internal.yaml)         |
| 事件契约            | [`contracts/asyncapi/`](contracts/asyncapi/)                                                   |
| JSON Schema         | [`contracts/json-schema/`](contracts/json-schema/)                                             |

所有请求、事件和事实必须携带 `tenantId`、`workspaceId`、`appId`、`environment`，以及 `eventId` 或 `decisionId`。HTTP 请求体中的 Scope 不作为可信来源，运行时 Scope 必须由身份会话或应用凭证解析。

## 工程门禁

后端聚合检查：

```bash
mvn test
```

前端契约、Lint 和生产构建：

```bash
cd frontend
npm run check
```

数据库与基础设施 Smoke：

```bash
bash scripts/infra-smoke.sh
```

测试与交付要求：

- 领域逻辑必须有单元测试，API 必须有契约覆盖。
- 消费者必须覆盖重复、乱序、重试和 DLQ。
- 租户查询和更新必须显式过滤 Scope。
- 外部副作用必须具备超时、有界重试、幂等键和可观测日志。
- 日志不得输出 Token、密钥、完整手机号或原始敏感 payload。
- 提交信息遵循 `type(scope): action` 形式的 Conventional Commits。

## 文档导航

| 文档                                                   | 用途                                     |
| ------------------------------------------------------ | ---------------------------------------- |
| [文档总入口](docs/README.md)                           | 文档目录和维护规则                       |
| [产品 PRD](docs/product-prd/README.md)                 | 产品目标、角色、能力和验收口径           |
| [技术方案](docs/technical-design/README.md)            | 架构、领域、安全、发布、计量和演进方案   |
| [研发执行计划](docs/DEVELOPMENT_PLAN.md)               | 任务 ID、状态、交付物和验收标准          |
| [控制台使用指南](docs/guides/console-operations.md)    | 控制台模块、权限和操作说明               |
| [开发者快速接入](docs/guides/developer-quickstart.md)  | 入驻、凭证、事件和 Decision API 接入     |
| [典型风控案例](docs/guides/typical-risk-scenarios.md)  | 登录、秒杀、营销、资金页面接入与动作映射 |
| [秒杀风控接入](docs/guides/flash-sale-risk-control.md) | 秒杀下单前决策、幂等、超时与降级处理     |
| [数据库说明](db/README.md)                             | 初始化、迁移、回滚和 fixture 约束        |
| [基础设施说明](infra/README.md)                        | Compose、Kafka、ClickHouse 和 Helm       |

## 当前开发重点

当前主任务为 `P0-OPS-B` 风险运营前端联调。静态 OpenAPI 生成、ESLint、TypeScript 和生产构建已经通过；真实 API、跨 Scope 缓存隔离和移动视口交互仍待验收。

后续任务顺序和状态只在 [研发执行计划](docs/DEVELOPMENT_PLAN.md) 中维护，README 不复制完整任务清单，避免状态漂移。

## License

本项目使用 [MIT License](LICENSE)。
