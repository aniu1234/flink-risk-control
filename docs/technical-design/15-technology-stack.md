# 15 技术选型方案（Technology Stack Selection）

> 状态：评审稿  
> 版本：v1.1  
> 目标：与 RiskFlow 风控 SaaS 产品方案与技术设计保持一致，形成可执行的技术基线

本文档定义本项目在**产品化 SaaS 阶段**的技术选型。  
选型原则是“前沿架构、稳定内核、分层演进”：新能力优先采用当前主线标准，但不让最新版本、复杂基础设施或未经验证的组件直接进入风控核心路径。所有技术栈围绕“租户隔离、低延迟决策、流批一致性、可追踪与可回滚”展开。

## 1. 选型范围与约束

### 1.1 选型边界

- 覆盖范围：平台控制面、在线决策服务、Flink 数据面、官网/工作台、计量计费、可观测性、发布与运维、数据与安全合规。
- 不在本文件内展开：具体数据表字段、接口细节和业务规则语义（分别由 DB 设计与领域章节管理）。
- 生效时间：自 V1.0 立项起作为默认技术基线，除非提交 ADR 并通过评审。

### 1.2 约束条件

1. 保留现有可复用资产（Spring Boot、Flink、MySQL、Kafka、Redis、Ant Design Pro）；
2. V1 继续使用既定的 **MySQL 8.0.x** 权威事务库；分析和归档不再让 MySQL 承担全部负载；
3. 多租户隔离优先于单租户性能优化；
4. 需要支持租户级配置快照、审批发布、可回滚；
5. 支持控制面与数据面的独立扩展和独立容灾；
6. 兼容逐步从共享实例走向企业专属资源池（Dedicated）路线；
7. 生产环境默认必须有可观测性闭环（指标、日志、链路、告警、SLO 证据）。

### 1.3 最终技术路线

本项目采用三条运行时边界：

| 运行时           | 推荐基线                        | 说明                                                            |
| ---------------- | ------------------------------- | --------------------------------------------------------------- |
| 控制面与在线决策 | Java 25 LTS + Spring Boot 4.1   | 负责 API、权限、规则管理、在线编排和租户运营                    |
| Flink 数据面     | Java 17 + Flink 2.3.0           | 独立构建、独立镜像、独立依赖，不再和控制面共享 Flink 运行时依赖 |
| 前端与契约工具链 | Node.js LTS + TypeScript strict | 使用 OpenAPI 3.1、AsyncAPI 3.0 和生成式客户端/校验器            |

不建议把 Java 25 直接用于 Flink Job，除非完成官方兼容性、Connector、Savepoint 和序列化 PoC。当前工程根 POM 的 Java 8 只能作为迁移过渡，不能作为目标架构基线。

### 1.4 不采用“全量最新”的原因

- 不把 PostgreSQL、TiDB、Pulsar、服务网格和微服务拆分同时引入，避免技术变量叠加。
- 不把 ClickHouse、Redis 或对象湖作为交易事实源，权威事实仍由事务库和 Kafka 事实流承担。
- 不把 LLM 放进同步决策路径；模型/LLM 只能作为异步分析、规则辅助或运营 Copilot。
- 不把 Virtual Threads 当作性能保证；下游调用仍必须有 deadline、bulkhead、熔断和容量上限。

## 2. 技术决策（技术栈总表）

| 层                   | 组件                                                                   | 选型                                                                                           | 采用理由                         | 备选项/替代                                                         | 风险与应对 |
| -------------------- | ---------------------------------------------------------------------- | ---------------------------------------------------------------------------------------------- | -------------------------------- | ------------------------------------------------------------------- | ---------- |
| 平台/管理端前端      | **React + TypeScript + Vite + Ant Design Pro + TanStack Query**        | 保留现有组件体系，补齐服务端状态、缓存、请求取消和并发刷新治理                                 | Next.js、Remix                   | 组件生态成熟但需统一交互约束与权限模型落地                          |
| 静态官网             | **Vite + Nginx + CDN + 对象存储回源**                                  | 轻量高端展示页可独立发布，不影响控制面发布周期                                                 | Next.js（SSR/ISR）、传统 CMS     | 当前方案前端较静态，SEO 与国际化需在构建配置中提前约束              |
| API 入口与网关       | **Envoy Gateway + Kubernetes Gateway API**                             | 使用标准化 Gateway/HTTPRoute，统一 TLS、认证、限流、灰度和 gRPC/HTTP 路由                      | APISIX、Kong、云厂商网关         | 需要 K8s Gateway API 运维能力；local 环境保留 Nginx 简化启动        |
| 身份认证             | **Keycloak（SaaS 内建 IdP）+ OAuth2/OIDC + JWT**                       | 支持 SSO、租户上下文映射、组织结构、会话与审计                                                 | Authing/Okta/企业内建 IdP        | 企业客户若要求统一 IdP 时增加联邦登录映射（SAML、LDAP）             |
| 后端控制面（平台端） | **Spring Boot 4.1 + Java 25 LTS + Spring Security + MyBatis-Plus**     | 使用现代 Spring 运行时和 Java LTS；保留现有 Java 生态与控制面模块化单体路线                    | Quarkus、Spring Boot 3.5         | 需要先完成 Java 25、Jakarta 和依赖兼容 PoC                          |
| 在线决策服务         | **独立部署的 Spring Boot 4.1 + Java 25 虚拟线程服务**                  | 低延迟链路独立扩展；虚拟线程用于受控阻塞适配器，核心计算保持无阻塞和有界超时                   | Quarkus、WebFlux                 | 不把虚拟线程当作无限并发；每个依赖仍需 bulkhead、deadline 和熔断    |
| 流式风险检测         | **Apache Flink 2.3.0 + CEP/DataStream + Java 17**                      | 当前主线稳定版本；保留 CEP，同时使用 DataStream/SQL 处理标准化事实和聚合                       | Flink 1.20.5、Kafka Streams      | Flink Job 与控制面分离 JDK；不得继续把 Java 8 作为 Flink 目标运行时 |
| 规则表达与策略执行   | **CEL 兼容表达式 + 自研编译 IR + 不可变决策快照**                      | 类型安全、可限制函数与资源预算，便于跨语言和在线/流式共享语义                                  | Aviator 兼容层、OPA/Rego、Drools | 先做 CEL 与旧 Aviator 双执行对账，规则解释和版本必须可回溯          |
| 工作流/审批          | **Temporal Durable Execution + 领域状态机**                            | 开通、计费、通知、补偿和支持会话需要可恢复长流程；发布状态机仍由领域服务持有                   | Camunda、Flowable、自研任务表    | Temporal 不进入同步决策路径；需限制 Workflow 版本和幂等副作用       |
| 规则/配置版本        | **数据库快照表 + Outbox + 版本签名 + 发布流水**                        | 与现有结构匹配，便于回溯复核                                                                   | GitOps（文件仓库）+ CRD 模式     | 文件型版本更强协作，但开发复杂度高，先以数据库快照为主              |
| 持久化数据库         | **MySQL 8.0（事务事实）+ ClickHouse（分析）+ S3/Paimon（归档湖）**     | 保留已梳理 Schema；按 OLTP/OLAP/归档分层，避免 MySQL 承担事件分析和历史明细扫描                | PostgreSQL 18、TiDB、StarRocks   | MySQL 仍需租户分区和归档；ClickHouse 不作为交易事实源               |
| 缓存与会话态         | **Redis 8.x Cluster + Lua/Functions**                                  | 统一承载幂等、在线特征、窗口计数、限流和短期快照索引                                           | Dragonfly、KeyDB                 | Redis 不是账单和决策事实源；热 Key、内存上限和故障重建必须演练      |
| 消息与事件总线       | **Apache Kafka 4.3.x（KRaft）+ Schema Registry**                       | 无 ZooKeeper 依赖；承载事件、事实、计量、Outbox 和重放；配合 AsyncAPI/Schema Registry 管理演进 | Pulsar、Redpanda                 | 必须建立分区、保留、ACL、Schema 兼容和 DLQ 规范                     |
| 对象存储             | **MinIO（本地）→ 兼容 S3 的对象存储（公有云）**                        | 存放规则快照、审计归档、导出报告                                                               | OSS/MinIO/SeaweedFS              | 跨环境对象一致性必须建立 manifest 与清单扫描机制                    |
| 分析与归档           | **ClickHouse + S3/Paimon**                                             | 支持实时看板、规则效果、租户用量和风险明细分析；原始事件与审计归档进入对象湖                   | Doris、StarRocks、Iceberg        | ClickHouse 只读事实投影；原始数据保留、删除和租户隔离单独治理       |
| 搜索与检索           | **MySQL + 全文 + 规划中的搜索服务（OpenSearch）**                      | 先满足基础查询与分页，后期接入更强检索体验                                                     | Elasticsearch、MeiliSearch       | 查询量/自由检索上升时需迁移到 OpenSearch                            |
| 日志/指标/链路       | **OpenTelemetry SDK + OTel Collector + Prometheus/Grafana/Loki/Tempo** | 统一 OTLP、采样、脱敏、批处理和多后端导出；不再把 Jaeger 作为唯一追踪后端                      | ELK、Datadog                     | Collector 组件稳定性分级管理；指标严格控制租户高基数                |
| 任务编排与异步执行   | **Cron/队列任务（Spring Scheduler + MQ Consumer）+ 统一幂等任务框架**  | 与当前架构兼容，无额外平台依赖                                                                 | Airflow、Dagster                 | 复杂 DAG 场景下任务重试和依赖管理需要外部引擎                       |
| 搜索与分析可视化     | **Grafana + 自研报表 API**                                             | 快速交付、和指标系统同源                                                                       | Superset、Metabase               | 大屏与用户自定义指标需后续规划数据语义层                            |
| 对外 API 契约        | **OpenAPI 3.1 + AsyncAPI 3.0 + JSON Schema**                           | REST、Kafka/Webhook 和异步事件均机器可读，可生成文档、校验器和 SDK                             | GraphQL、纯手写文档              | 契约仓库必须纳入兼容性检查和消费者回归                              |
| 内部服务通信         | **gRPC + Protobuf；模块化单体内部优先进程内调用**                      | 只有真正拆分的高吞吐服务才引入 RPC；协议跨语言、可生成、可观测                                 | Dubbo Triple、OpenFeign          | 不为模块化单体提前制造网络跳数；协议必须版本兼容                    |
| 配置中心             | **数据库驱动配置 + 版本化发布通道（逐步过渡）**                        | 和当前发布模型匹配，便于灰度验证                                                               | Nacos、Apollo、Consul            | 单点更新风险，需双写与发布幂等                                      |
| CI/CD                | **GitHub Actions + Maven + pnpm + Docker Buildx + Trivy + SBOM**       | 轻量实施，支持多模块并行构建和安全扫描                                                         | GitLab CI、Jenkins               | 并发作业策略不当会导致流水线抖动，需资源配额                        |
| 基础设施与部署       | **Kubernetes + Helm + Terraform + GitOps（Argo CD）**                  | 与 SaaS 多环境一致性最好，便于回滚和审计                                                       | ECS/Fargate、Cloud Run、传统 VM  | K8s 学习成本高，但长期性价比和稳定性最优                            |
| 监控告警与事件响应   | **Prometheus Alerts + 响应模板 + 告警路由 + 工单化链接**               | 告警可追踪到具体租户和决策版本                                                                 | PagerDuty、Opsgenie              | 报警噪音问题需通过分级策略和静默规则治理                            |
| 支付与财务           | **首期：Stripe/Chargebee 适配器 + webhook 计费模型（影子）**           | 商业化测试周期短，先对齐账务主链路                                                             | Adyen、 Paddle                   | 第三方账务策略差异影响税务字段映射，需提前抽象适配层                |

## 3. 统一技术约定（V1.0 默认值）

### 3.1 代码与版本约定

- 后端：`Java 25 LTS`（控制面、在线决策服务）；
- Flink Job：`Java 17` 运行时，与控制面独立构建和发布；
- 前端：`Node 20+`、`TypeScript strict`、`Ant Design Pro 规范化页面骨架与菜单模型`；
- 数据库：`InnoDB`，`utf8mb4`，`collation=utf8mb4_0900_ai_ci`；
- 时区：统一使用 `UTC` 存储，UI 与租户区展示时再转本地；
- 接口：版本化（如 `/api/v1/...`）、`trace-id` 贯穿网关→决策→Flink；
- 接口契约：REST 使用 OpenAPI 3.1，事件使用 AsyncAPI 3.0，跨语言 RPC 使用 Protobuf/gRPC；关键字典与错误码必须保持同义映射；
- 安全：所有服务支持 `TLS1.2+`，密钥不入 Git、镜像和日志。

### 3.2 多租户与命名约定

- 全量资源命名必须携带：`tenant_id` + `app_id` + `environment`；
- 请求级主键统一包含：`request_id`、`tenant_id`、`decision_id`；
- 数据分层使用 “`rf:{tenant}:{app}:{env}:...`” 作为通用命名约定；
- 消息 envelope 必须包含版本、租户、应用、环境、schema version、签名字段；
- 所有可审计事件都必须保留 `actor`、`source`、`justification`（变更原因）。

### 3.3 交付约定

1. 采用“影子发布 + 对账 + 灰度”；
2. 任何关键能力必须具备 `回退路径`（回退到上一稳定快照/镜像/路由）；
3. 变更必须可追溯到 PR、发布工单、审计记录；
4. 公开 API 与消息 schema 变更必须有兼容性说明。

## 4. 数据与计算链路架构（技术选型落地图）

```mermaid
flowchart TB
    U["租户用户 / 开发者"] --> GW["网关 / Ingress"]
    GW --> WEB["Ant Design Pro 管理控制台 + 官网(静态站)"]
    GW --> CP["控制面(Spring Boot)"]
    GW --> DEC["在线决策服务"]
    WEB --> CP
    CP --> DB["MySQL 8.0"]
    CP --> CACHE["Redis 集群"]
    CP --> KAFKA["Kafka 事件总线"]
    DEC --> CACHE
    DEC --> KAFKA
    KAFKA --> FLINK["Flink CEP 集群"]
    FLINK --> DB
    FLINK --> KAFKA
    KAFKA --> OBS["对象存储（MinIO/S3）"]
    OBS --> ANALYSIS["分析查询与归档"]
    CP --> OBS
    CP --> O11Y["OpenTelemetry / Prometheus / Grafana / Loki / Tempo"]
    DEC --> O11Y
    FLINK --> O11Y
    CP --> WEBHOOK["Webhook / 计费适配器"]
```

## 5. 关键技术选型决策说明（ADR 化摘要）

- **ADR-PLT-001：控制面先模块化单体，数据面分离部署**  
  原因：快速交付与可控隔离比“纯微服务化”更符合 V1.0；
  约束：领域边界必须提前定义，禁止控制面直接调用 Flink 状态接口。

- **ADR-PLT-002：在线决策与 Flink 异步决策分离**  
  原因：在线链路强调 p95 延迟，Flink 强调吞吐与事件相关规则；职责分离可显著降低耦合；
  风险：指标口径可能分歧，需通过同一 decision_fact 进行统一对账。

- **ADR-PLT-003：MySQL + Redis + Kafka 作为 V1.0 三位一体底盘**  
  原因：满足事务、实时和缓冲三类诉求，团队已有经验；
  应对：提前定义“共享 Schema 下的租户路由规范”和“超大租户迁移门槛”。

- **ADR-PLT-004：先数据库配置快照而非 GitOps 首发**  
  原因：避免把配置与发布系统同时重构；优先稳定业务发布和回滚；
  应对：新增配置 schema 校验与签名验证。

## 6. 技术债与短期规避项（V1.0）

| 当前技术债                               | 本期处理方式                                   | 复盘/清除时机                          |
| ---------------------------------------- | ---------------------------------------------- | -------------------------------------- |
| Flink 与 Web 代码一致性（Java 版本差异） | 短期分开编译与运行目标；公共模型限制在兼容语法 | 完成 Flink 升级 PoC 后统一             |
| 生产环境凭证与部署安全                   | 当前采用环境变量注入 + 密钥引用                | 接入 KMS/Vault 后逐步移除明文占位      |
| 事件 schema 验证                         | 先 JSON Schema + 运行时校验                    | 引入 Schema Registry 后统一管理        |
| 多租户专属资源自动化                     | 目前支持路由与抽象，未完全自动扩容             | 3–6 个月内补足                         |
| 运维自动化与告警分级                     | 基础告警已覆盖主要指标                         | 完整值班流程、Runbook 与演练标准待补充 |

## 7. 验收与切换规则（技术选型生效门槛）

1. 代码构建与部署：所有服务在 CI 可在 `main` 打包镜像并推送 digest；
2. 可观测性：核心服务具备 P95、错误率、队列 lag、checkpoint、快照切换时延；
3. 多租户隔离：无租户数据串读/误路由的自动化回归测试通过；
4. 发布回退：任何一次发布必须证明“一键回退”到上一镜像 + 上一快照有效；
5. 账务与事件一致性：计量事件、风险事实、发布版本可追踪并对账；
6. 安全基线：密钥不进入镜像、日志不落敏感数据、TLS 覆盖所有外部通信。

## 8. 下一步

技术选型确认后，建议直接进入实施节奏：

1. **先冻结选型文档**（本文件）并补齐 ADR；
2. 在 `docs/technical-design/README.md` 与技术任务看板标注“技术栈已约定”；
3. 进入开发时按章节输出：
   - 基础环境与开发脚手架（环境、Docker/K8s、CI）；
   - 控制面与决策服务双 repo/双服务工程结构确认；
   - 可观测性与告警链路验收脚本；
   - Figma/设计与前后端交互契约补齐。

---

## 9. 版本与变更记录

| 版本 | 日期       | 更新人   | 变更要点                                                                                                                   |
| ---: | ---------- | -------- | -------------------------------------------------------------------------------------------------------------------------- |
| v1.0 | 2026-08-17 | 系统协作 | 新建“技术选型方案”并形成技术基线与分层决策                                                                                 |
| v1.1 | 2026-08-18 | 系统协作 | 引入 Java 25/Flink 2.3 分层运行时、CEL、Kafka KRaft、ClickHouse、Temporal、Envoy Gateway 和 OpenTelemetry，并明确 PoC 门禁 |
