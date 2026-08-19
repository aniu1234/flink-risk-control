# RiskFlow V1.0 开发计划

> 状态：执行中  
> 计划基线：PRD v1.4、技术方案 v0.1、MySQL 8 完整 Schema   
> 计划周期：12 周，按两周一个迭代，允许相邻阶段并行  
> 目标：完成一个新租户可自助开通、接入、发布规则、获取决策、处理风险并查看用量的可试运行 SaaS 版本

## 0. 当前执行基线

> 盘点日期：2026-08-19
> 当前阶段：`P0-OPS-B` 开发中，当前切片为风险运营前端工作台
> 状态口径：仅代表代码和文档存在情况；尚未执行的构建、测试、迁移和联调不得标记为完成

### 0.1 已实现能力矩阵

| 模块或领域 | 状态 | 当前已实现 | 主要缺口 |
|---|---|---|---|
| 工程约束与目录 | `DONE` | Agent 约束、Maven 多模块、contracts/libs/services/streaming/frontend/infra/db 分层 | CI 目录边界检查和依赖规则自动化 |
| 契约 | `PARTIAL` | DecisionFact JSON Schema、EventEnvelope、AsyncAPI、部分 OpenAPI | 当前新增 API 尚未全部回写 OpenAPI；兼容性检查未接入 CI |
| 数据库 | `PARTIAL` | 完整 Schema、顺序初始化、增量迁移、runtime compatibility、回滚说明 | 未接入 Flyway/Liquibase；未完成空库与存量库迁移演练 |
| 本地基础设施 | `PARTIAL` | MySQL、Redis、Kafka KRaft、ClickHouse、Kafka UI、Adminer Compose | 应用服务未纳入 Compose；OTel、Prometheus、staging 配置未实现 |
| 平台内核 | `PARTIAL` | ID、TenantContext、Redisson Adapter、有限重试边界 | 统一时钟、Topic/Redis Key 构造器、观测上下文仍需补齐 |
| 决策内核 | `PARTIAL` | Aviator 编译、无状态规则执行、解释模型 | 执行资源上限、超时、CEL PoC、规则兼容矩阵未完成 |
| SaaS 控制面 | `PARTIAL` | 试用入驻、首位管理员、Owner 角色、试用权益与凭证、生产入驻、JWT、RBAC、策略、发布、Outbox | 跨租户平台运营、成员目录、计量账单、工单与支持会话未收口 |
| 配置分发 | `PARTIAL` | Kafka 命令消费、手动提交、PREPARE/ACTIVATE ACK | 消费幂等表、乱序测试、数据库租约、多实例协调未完成 |
| 在线决策 | `PARTIAL` | 可信凭证 Scope、请求幂等、Redis 热特征、事实发布、超时降级、两阶段激活和版本 fencing | 生产性能、容量、故障与多租户压测仍需完成 |
| Flink 数据面 | `PARTIAL` | Flink 2.2.1 模块、Kafka/CEP/规则运行基础代码 | 与新快照协议联调、TenantSubjectKey 隔离证明、Savepoint/乱序/迟到验收未完成 |
| 异步 Worker | `PARTIAL` | DecisionFact 消费、Inbox 去重、事实与用量事务落库、有界重试和 DLQ | 通知/Webhook、DLQ 人工重放、Temporal、完整消费者测试未完成 |
| Analytics | `PARTIAL` | ClickHouse 投影、租户范围汇总 API、逻辑去重 | 前端看板接入、冷热分层、Paimon/S3、对账和查询限额未完成 |
| 租户工作台前端 | `PARTIAL` | 真实会话与 Scope、权限菜单、总览、租户应用、有效 RBAC、凭证、策略发布、开发者中心和当前租户生产入驻 | 风险运营 UI、成员角色编排、分析、用量账单、通知工单和独立平台端未完成 |
| 测试与交付 | `PARTIAL` | Maven 聚合、前端构建/Lint、OpenAPI 类型漂移、路由拆分及有限重试/幂等/Scope 单测 | 隔离、消息乱序/DLQ、端到端与前端关键路径自动化仍有缺口 |

### 0.2 当前关键判断

1. `B0`、`B1`、`B2` 和试用/生产入驻切片已有验收记录；后续状态仍以任务级验收为准，不能按页面存在推断整个里程碑完成。
2. 发布主链已经具备 `DRAFT -> APPROVED -> DEPLOYING -> READY -> ACTIVATE -> ACTIVE`，但缺少超时、失败重试和回滚，因此暂不能用于生产。
3. DecisionFact 到 Worker/Analytics 已具备 Phase 1 事实链；通知、Webhook、账单对账和冷热分层仍未形成完整运营闭环。
4. 前端已经由真实登录会话、四级 Scope 和服务端权限菜单驱动；当前最大功能缺口是 Risk Operations UI 与后续商业化页面的数据接口。
5. 旧 Demo 页面和兼容代码仍存在；只有新主链稳定后才能按迁移计划删除。

### 0.3 后续执行顺序

| 执行阶段 | 对应里程碑 | 目标 | 前置条件 |
|---|---|---|---|
| `B0` 基线收口 | M0 | 所有当前模块可构建，数据库可初始化，契约与实现对齐 | 无，下一步立即执行 |
| `B1` 身份与租户闭环 | M1 | 用户登录后获得可信 Scope、权限菜单、应用环境上下文 | B0 通过 |
| `B2` 在线决策闭环 | M2 | 请求幂等、决策执行、DecisionFact 发布、Worker 落库可追溯 | B1 TenantContext 稳定 |
| `B3` 规则与发布闭环 | M3 | 规则测试、审批、发布、Flink/Online ACK、超时和回滚 | B2 事实链可观测 |
| `B4` 风险运营与输出 | M4 | 风险详情、告警、案件、处置、Webhook 和补偿 | B2/B3 完成 |
| `B5` 计量与平台运营 | M5 | 权益、配额、用量对账、基础账单、工单和支持会话 | B4 事实口径稳定 |
| `B6` 稳定性与试点 | M6/M7 | 安全、性能、恢复、灰度和试点上线 | B1-B5 验收通过 |

### 0.4 B0 基线收口记录

该迭代已经完成，保留以下表格作为基线验收记录。当前任务顺序以 0.5 节任务状态和本节顶部“当前阶段”为准。

| ID | 优先级 | 状态 | 任务 | 交付物 | 验收标准 |
|---|---|---|---|---|---|
| `B0-01` | P0 | `DONE` | 全 Maven 聚合构建与测试基线 | 2026-08-18：修复契约包名、跨模块类型引用、成员默认值及测试密钥；11 个模块构建成功，13 个测试通过 | `mvn test` 通过；所有聚合模块可编译 |
| `B0-02` | P0 | `DONE` | 前端 TypeScript 构建基线 | 2026-08-18：`tsc && vite build` 通过，3041 个模块完成转换；记录客户端主包拆分为后续性能项 | `npm run build` 通过，无手写重复契约新增 |
| `B0-03` | P0 | `DONE` | 空库初始化演练 | 2026-08-18：MySQL 8.4 空库顺序初始化成功，创建 90 张表；Control 启动并真实写入租户返回 HTTP 201；记录见 `db/verification/B0-03-empty-database-init.md` | `db/init` 在空 MySQL 8.4 一次成功；控制面启动不缺列 |
| `B0-04` | P0 | `DONE` | 存量迁移与回滚演练 | 2026-08-18：MySQL 8.4 存量基线连续执行两轮迁移成功；无损回滚恢复旧 Outbox 状态，Release/Outbox 新旧字段及行数完整；记录见 `db/verification/B0-04-existing-database-migration-rollback.md` | 迁移可重入；存量 Outbox/Release 数据不丢失 |
| `B0-05` | P0 | `DONE` | OpenAPI/AsyncAPI 契约同步 | 2026-08-18：OpenAPI 12 条路径覆盖前端 13/13 个操作；AsyncAPI 补齐 Worker/Analytics 消费及 DLQ；统一错误模型，全部 Schema 引用解析成功 | 当前前端调用的 API 均进入 OpenAPI；Schema 引用有效 |
| `B0-06` | P1 | `DONE` | 本地依赖 smoke | Compose 启动说明、Kafka Topic 初始化脚本、`infra/verification/B0-06-local-infrastructure-smoke.md` | MySQL/Redis/Kafka/ClickHouse 健康检查通过 |
| `B0-07` | P1 | `DONE` | 清理过期实现文档 | 发布、Outbox、命令消费和 Online 文档统一 implemented/in progress/planned 状态；文档索引对齐 `db/infra/scripts` | 文档不再把已实现 Outbox、分发和 ACK 标记为下一阶段 |

#### B0 退出条件

- 后端聚合构建、单元测试和前端构建全部通过。
- 空库初始化、存量迁移和最小回滚各完成一次记录。
- 控制面、Online、Worker、Analytics 均能使用独立配置启动。
- OpenAPI、AsyncAPI、JSON Schema 与当前接口和 Topic 一致。
- 未解决问题有负责人、优先级、影响范围和计划阶段，不以隐式 TODO 存在。

### 0.5 B1-B6 交付切片

| 阶段 | P0 开发切片 | 阶段验收主链 |
|---|---|---|
| B1 | 登录/刷新/退出、租户选择、应用环境列表、服务端权限菜单、凭证、审计、前端缓存隔离 | 登录 -> 选择租户 -> 选择应用环境 -> 权限菜单与接口一致 |
| B2 | Decision 请求幂等、Redis Adapter、超时降级、DecisionFact Kafka Publisher、Worker Inbox、事件接入记录 | 同一请求重复提交返回同一 decisionId；事实可从 Kafka 追到 MySQL |
| B3 | 规则测试用例持久化、审批、发布超时、失败重试、回滚命令、Flink 快照消费、运行版本对账 | 创建规则 -> 测试 -> 发布 -> Online/Flink 激活 -> 回滚 |
| B4 | decision_rule_hit、风险详情、告警/案件、处置回传、Webhook/通知、DLQ 重放 | 决策 -> 风险解释 -> 人工处置 -> 输出补偿 |
| B5 | 试用入驻基础 Scope 已实现；后续补身份绑定、entitlement、quota、凭证、usage summary、对账、基础账单、生产开通任务和支持会话 | 用量事实 -> 汇总 -> 权益校验 -> 账单预览 |
| B6 | 跨租户矩阵、压测、故障演练、备份恢复、Savepoint、灰度和 Runbook | staging 全链路通过后选择低风险租户试点 |

#### B1 身份与租户任务

| 任务 ID | 优先级 | 状态 | 任务 | 主要产物 | 验收标准 |
|---|---|---|---|---|---|
| `B1-01` | P0 | `DONE` | 会话生命周期 | 受信身份交换、Access/Refresh Token 轮换、当前会话退出、OpenAPI、迁移、单测及 `db/verification/B1-01-identity-session-lifecycle.md` | 旧 Refresh Token 不可重放；退出后 Access/Refresh Token 均失效 |
| `B1-02` | P0 | `DONE` | 可用 Scope 查询 | `GET /api/v1/me/scopes`、层级 Scope DTO、OpenAPI 1.3 与越界 workspace 隔离单测；2026-08-18 聚合测试 13/13 通过 | 用户只能看到有效成员关系覆盖的 Scope |
| `B1-03` | P0 | `DONE` | 有效权限与服务端菜单 | `GET /api/v1/me/access`、批量权限聚合、拒绝优先、服务端菜单目录、OpenAPI 1.4、权限唯一键迁移及 `db/verification/B1-03-permission-access.md` | 菜单可见性与接口授权结果一致；2026-08-18 聚合测试 14/14 通过，拒绝规则覆盖允许规则 |
| `B1-04` | P0 | `DONE` | 应用凭证与审计 | Scope 隔离的凭证创建/查询/轮换/吊销、Secret 哈希存储、一次展示、请求幂等、敏感操作审计、OpenAPI 1.5 及 `db/verification/B1-04-credential-audit.md` | 密钥仅创建和轮换响应可见；2026-08-18 聚合测试 18/18 通过，重复请求被拒绝，轮换和吊销可追溯 |
| `B1-05` | P0 | `DONE` | 前端身份与 Scope | 受信身份登录、Refresh Token 单飞轮换、退出、Scope 换发会话、服务端权限菜单、旧请求丢弃与缓存隔离、响应式控制台壳及 `docs/verification/B1-05-frontend-auth-scope.md` | 2026-08-18 生产构建通过；桌面与 390px 移动视口验收通过，未登录控制台正确回跳登录页 |
| `B1-06` | P0 | `DONE` | B1 主链验收 | 全局路径 Scope 拦截、跨租户隐藏、无会话拒绝、B1 MySQL 夹具、身份到菜单 API Runner、[契约与端到端记录](verification/B1-06-mainline-acceptance.md) | 登录到权限菜单主链通过，AC-T01/AC-T03/AC-T09 与 B1 退出条件满足（2026-08-18） |
| `B2-01` | P0 | `DONE` | 同步决策请求幂等 | Redisson 有界锁、租户全 Scope Redis Key、首次决策 TTL 缓存、重复请求单测及 [验收记录](verification/B2-01-decision-idempotency.md) | 2026-08-18 Reactor 测试 10/10；8 并发调用仅执行一次；租户与环境缓存隔离通过 |
| `B2-02` | P0 | `DONE` | Decision API 可信 Scope | 应用凭证内部解析契约、服务端 Scope 注入、请求体 Scope 防伪、Redisson 短 TTL 缓存、OpenAPI 1.0、[验收记录](verification/B2-02-trusted-scope.md) | 2026-08-18 Reactor 测试 28/28；Control/Online 真实链路 7 个场景通过，越权默认拒绝，缓存键不含明文 Secret |
| `B2-03` | P0 | `DONE` | 事件接入与校验 | 可信事件信封、v1 Schema/语义校验、`event_ingest` 权威记录、重复状态、坏数据查询与修正重放、Outbox/Kafka 投递、OpenAPI 1.1 / AsyncAPI 1.2 | Reactor 38/38；MySQL 8.4、Redis 7.4、Kafka KRaft 真实链路验收通过，见 `docs/verification/B2-03-event-ingest.md` |
| `B2-04` | P0 | `DONE` | 决策事实发布 | `decision_request`、DecisionFact 事件、Outbox/Kafka SDK、消费幂等、[验收记录](verification/B2-04-decision-fact.md) | 2026-08-18 Reactor 测试 48/48；MySQL 8.4、Redis 7.4、Kafka KRaft 真实链路、补偿、消费幂等及敏感日志门禁通过 |
| `B2-05` | P0 | `DONE` | 在线特征与降级 | Redisson 特征 Adapter、总超时预算、环境级 fail policy、降级响应与事实字段、[技术设计](technical-design/26-online-features-and-degradation.md)、[验收记录](verification/B2-05-online-features.md) | 2026-08-18 Reactor 52/52；Redis 热特征及三种降级策略、MySQL/Kafka 事实链和敏感日志门禁通过 |
| `B2-06` | P0 | `DONE` | B2 主链验收 | 幂等并发、Scope 隔离、事实链、故障降级、P95 基准记录及 [验收记录](verification/B2-06-mainline-acceptance.md) | 2026-08-18 完成 16 并发幂等、Scope 隔离、事实链和故障降级验收；100 请求本地 P95 为 2.440ms |
| `B5-01` | P1 | `DONE` | 试用入驻基础 Scope | 原子创建 PENDING 租户/默认工作空间/应用/环境，IN_PROGRESS 入驻任务、OpenAPI 1.6、幂等迁移、开发指南、调用示例和 5 个专项测试 | 2026-08-18 Reactor 40/40；2026-08-19 MySQL 8.4.10 真实 HTTP 创建、重放和 Scope 隔离验收通过 |
| `B5-02` | P1 | `DONE` | 试用入驻完成闭环 | 管理员与 Owner 角色、试用订阅、权益快照、一次性凭证、租户 TRIAL、任务 DONE、OpenAPI 1.7、初始化 SQL、Scope 白名单及 [验收记录](verification/B5-02-trial-onboarding-acceptance.md) | 2026-08-19 Reactor 31/31、MySQL 8.4.10 正常链路、重放、Scope 越权和七类副作用事务回滚验收通过 |
| `B5-03` | P1 | `DONE` | 生产上线编排 | 申请、审批/驳回、任务步骤持久化、Temporal Worker、资源路由、运行时画像、初始发布、ACK 门禁、开放流量及逆序补偿，详见 [验收记录](verification/B5-03-production-onboarding-saga.md) | 仅发布状态达到 ACTIVE 后开放生产流量；失败 Saga 不删除共享资源并保留完整步骤状态 |
| `B6-01` | P1 | `DONE` | 前端数据访问基线 | TanStack Query、Scope Query Key、请求取消、缓存失效、发布轮询、路由与 vendor 拆包及 [验收记录](verification/B6-01-frontend-query-baseline.md) | 生产构建与 ESLint 已通过，缓存严格按四级 Scope 隔离 |
| `B6-02` | P1 | `DONE` | OpenAPI 前端类型收口 | `openapi-typescript` 生成 Control 与 Risk Operations 类型、主链 DTO、CI 契约漂移门禁及 [验收记录](verification/B6-02-openapi-type-drift-gate.md) | 2026-08-19 干净生成、漂移探针、恢复生成、ESLint 和生产构建全部通过 |
| `B6-03` | P1 | `DONE` | 控制台能力面 | 九个业务模块页面、分组导航、全局搜索、真实空态/错误态、凭证与当前租户生产入驻接口及 [验收记录](verification/B6-03-console-capability-surface.md) | 前端构建、Lint、契约漂移和菜单 DENY 优先回归通过；planned 页面无伪实时数据 |
| `P0-OPS-A` | P0 | `DONE` | 风险运营后端闭环 | 决策检索/详情、命中解释、案件状态机、人工反馈、业务处置回传、标签、关系迁移和独立 OpenAPI，详见 [阶段记录](verification/P0-OPS-A-risk-operations-backend.md) | 决策事实不可变；写操作幂等并显式租户过滤；案件流转采用乐观锁 |
| `P0-OPS-B` | P0 | `IN_PROGRESS` | 风险运营前端 | 风险列表、命中解释、人工反馈、业务回传、案件列表、状态流转、标签与决策/案件双向钻取 | 使用生成类型，缓存按四级 Scope 隔离；写操作同步失效列表及当前详情缓存 |

### 0.6 计划维护规则

1. 每个任务只允许 `PLANNED -> IN_PROGRESS -> DONE`；验收未通过不得标记 `DONE`。
2. 同一时间只推进一个主阶段；允许并行的任务必须共享同一阶段退出条件。
3. 每次实现完成同步更新本节矩阵、任务状态、契约、迁移和测试缺口。
4. 新需求先映射到 B1-B6；不能证明阻塞当前主链的需求进入后置清单。
5. 后续对话中使用任务 ID，例如“实施 `B0-01`”，避免“继续下一步”产生范围漂移。

## 1. 交付范围

### 1.1 V1.0 必须交付

| 领域 | 交付内容 |
|---|---|
| 身份与租户 | 平台用户、租户、成员、角色、应用、环境、凭证、租户切换 |
| 数据隔离 | HTTP、Kafka、Flink State、MySQL、Redis、Webhook、导出和日志统一 Scope |
| 事件与决策 | 可信事件信封、事件落库、幂等、同步 Decision API、异步流式决策 |
| 规则与发布 | 规则版本、测试、审批、快照、PREPARE/ACTIVATE、回滚和审计 |
| 风险运营 | 风险详情、命中规则、告警、案件、人工反馈、业务处置回传 |
| 商业化 | 套餐、权益、配额、影子计量、用量账本、基础账单和对账 |
| 平台运营 | 租户开通、暂停、恢复、注销、通知、工单和支持会话 |
| 质量保障 | 多租户安全、性能、故障恢复、迁移演练、灰度发布和试点上线 |

### 1.2 明确后置

机器学习训练平台、可视化 CEP 编排、复杂案件调查、在线支付、自动开票、跨地域双活和自助专属集群不进入本计划主路径。

## 2. 开发原则

1. 先锁定租户上下文、动作字典、事件协议和决策事实，再并行开发页面与服务。
2. 数据库采用 `expand -> migrate/backfill -> switch -> contract`，禁止直接破坏旧表。
3. 新链路先影子运行和双写对账，再逐租户切换；旧链路保留明确下线时间。
4. 所有跨服务动作使用 Outbox、幂等键、状态机和可重试补偿，不依赖分布式事务。
5. 每个阶段必须有可演示增量和退出条件，未达到退出条件不得进入生产试点。

## 3. 12 周里程碑

| 阶段 | 周期 | 主要工作 | 阶段交付物 | 退出条件 |
|---|---:|---|---|---|
| M0 基线与契约 | W1 | 固化现有 Demo 样本；接入 Flyway/Liquibase；确定 OpenAPI、事件 Schema、动作字典、错误码和测试数据；补齐基础指标与日志 | 迁移脚本骨架、契约仓库、回归样本、开发环境运行说明 | 旧链路可 smoke；Schema 可在 MySQL 8 staging 演练；契约评审通过 |
| M1 SaaS 控制面 | W2-W3 | 租户、成员、角色、应用、环境、凭证、TenantContext、RBAC、审计；完成默认租户迁移映射 | 控制面 API、租户工作台基础页面、凭证轮换、租户上下文中间件 | AC-T01、AC-T03、AC-T09 通过；无 Scope 请求默认拒绝 |
| M2 事件与在线决策 | W4-W5 | 可信事件信封、事件校验、坏数据、`event_ingest`、`decision_request`、幂等记录；Decision API、在线特征、超时和降级 | Decision API、SDK/示例、事件接入页、同步决策链路 | AC-01~AC-07、同步 P95 目标和重复请求原决策返回通过 |
| M3 规则运行与流式隔离 | W6-W7 | `rule_set`/`rule_version`；编译校验；Runtime Snapshot；Flink TenantSubjectKey；规则广播；输出 Outbox；发布 ACK 和回滚 | 规则生命周期、发布中心、Flink 隔离版本、运行版本对账 | 规则 60 秒内生效；DEV/PROD 与租户间状态不混合；失败可回滚 |
| M4 风险运营与可靠输出 | W8-W9 | `decision_fact`、规则命中、输出、处置回传；告警、incident、risk_case、Webhook、通知、API 日志、重试和补偿 | 风险详情、告警/案件页面、Webhook 重放、业务处置接口 | 结果可解释；输出失败可追踪补偿；标准动作展示完整 |
| M5 计量与平台运营 | W10 | 订阅、权益、配额、影子计量、`usage_ledger`、对账、基础账单；开通任务、工单、支持会话、公告 | 套餐/用量/账单页面、开通向导、工单和支持模式 | 配额误差可对账；支持访问受限时效和全量审计 |
| M6 稳定性与上线准备 | W11 | 全链路压测；跨租户安全矩阵；Kafka/Flink/MySQL/Redis 故障演练；备份恢复；迁移回滚；灰度门禁 | staging 报告、恢复报告、上线 Runbook、停止和回滚条件 | 无阻断级安全问题；恢复和回滚演练通过；关键 SLO 达标 |
| M7 试点上线 | W12 | 选择低风险租户灰度；双写对账；观察决策、计量、输出和支持指标；复盘并扩大范围 | 试点报告、问题清单、生产变更单、运营交接 | 试点租户完成首决策和首个用量周期；无数据混租和不可回滚变更 |

## 4. 并行工作流

| 工作流 | 负责范围 | 关键依赖 | 主要产出 |
|---|---|---|---|
| 控制面后端 | IAM、租户、应用、规则、发布、计量、工单 | M0 契约与 Schema | API、领域服务、迁移脚本、审计事件 |
| 决策与数据面 | EventEnvelope、Decision API、Flink、Sink、Outbox | M1 TenantContext、M2 事实模型 | 在线服务、Flink Job、快照分发、补偿任务 |
| 前端与开发者体验 | 官网入口、租户工作台、规则发布、风险、用量、API 文档 | API 契约稳定；M1/M2 页面模型 | 页面、权限菜单、错误态、接入向导 |
| 测试与质量 | 单测、契约、集成、隔离、性能、恢复、验收 | 每阶段可运行增量 | 自动化用例、测试数据、质量门禁报告 |
| 平台与 SRE | 环境、密钥、监控、告警、备份、发布和 Runbook | M0 指标与部署基线 | staging/prod 配置、仪表盘、演练记录 |

## 5. 重点开发切片

### 5.1 第一优先级：不能后移

1. `TenantContext` 和 Scope 校验：所有入口必须能解析并拒绝缺失或冲突上下文。
2. 权威动作字典：`ALLOW/WARN/VERIFY/REVIEW/LIMIT/DISABLE/BLOCK` 在规则、决策、页面和回传协议中统一。
3. 决策事实链：事件、请求、事实、命中、输出和处置表必须能通过 ID 和 Scope 追溯。
4. 配置快照发布：运行时只使用不可变快照，发布必须有 ACK、版本对账和回滚。
5. 幂等与补偿：请求、事件、输出、Webhook、用量和账单调整都必须有唯一幂等键。
6. 审计和数据生命周期：高危操作、支持访问、导出、租户状态变化和删除任务全部留痕。

### 5.2 可并行但不得阻塞主链路

1. 官网视觉优化、复杂看板、规则效果高级分析。
2. 多通道通知和完整客户成功工作台。
3. 专属资源路由的真实迁移；V1.0 先完成模型和共享资源实现。
4. 在线支付、自动开票和外部计费适配器的生产接入。

## 6. 数据库与迁移执行顺序

| 顺序 | 数据范围 | 执行动作 | 切换标准 |
|---:|---|---|---|
| 1 | 控制面表 | 建立租户、身份、应用、环境、凭证、角色和审计表 | 新接口全部带 Scope，旧接口限制为迁移用途 |
| 2 | 规则表 | 将 `rule_config` 映射到 `rule_set`、`rule_definition`、`rule_version`、`rule_test_case` | 新旧规则数量、版本和动作映射一致 |
| 3 | 风险表 | 将 `risk_result` 映射到 `decision_fact`、`decision_rule_hit`、`decision_output` | 风险等级、动作、时间和来源事件可追溯 |
| 4 | 事件和请求 | 启用 `event_ingest`、`decision_request`、幂等记录和坏数据记录 | 重复、乱序、迟到和拒绝事件均可查询 |
| 5 | 计量和运营 | 启用 `usage_ledger`、权益、配额、账单、工单和支持会话 | 影子计量与接入/决策事实对账通过 |
| 6 | 收口旧表 | 旧读接口下线，保留只读归档和回滚窗口 | 连续一个稳定周期无旧接口流量 |

## 7. 阶段质量门禁

### 功能门禁

- PRD P0 功能有对应 API、页面、数据表和验收用例。
- 新增功能必须带正向、异常、重复请求和越权用例。
- 规则发布、租户状态、账单和支持会话使用显式状态机，不允许直接修改终态。

### 数据门禁

- 所有租户业务查询、更新、删除都带 `tenant_id` 和应用环境范围。
- 分区表主键、唯一键满足 MySQL 8 约束；迁移可暂停、重入和回滚。
- 事件、决策、用量、账单和审计均能按 `trace_id/request_id` 追溯。

### 上线门禁

- 跨租户数据泄露为零。
- 同步 Decision API P95 不超过 200 ms。
- 规则发布生效不超过 60 秒。
- 输出成功率达到 99.9% 基线，失败记录可补偿。
- 用量对账误差不超过 0.1%。
- 备份恢复、Flink Savepoint、数据库回滚和应用回滚至少各演练一次。

## 8. 主要风险与处理

| 风险 | 影响 | 处理策略 | 停止条件 |
|---|---|---|---|
| 旧表与新事实模型双写不一致 | 风险查询和计量口径不一致 | 双写、按 Scope 对账、保留回放任务 | 差异无法定位或持续扩大 |
| Flink State 结构变化 | 状态丢失或跨租户污染 | 先做 Savepoint 兼容验证；失败时停机迁移并回放 | 无法证明状态隔离和恢复正确 |
| Scope 漏传 | 越权或数据混租 | 网关、服务、Repository、消费端四层拒绝 | 任一跨租户用例成功 |
| 计量过早拦截 | 影响客户业务 | 先影子计量，再软限额，最后硬限额 | 对账未达到 99.9% |
| V1.0 范围膨胀 | 主链路延期 | P0/P1/P2 变更评审，后置项不进入当前迭代 | 影响 M2/M3 主链路里程碑 |
| 发布不可回滚 | 生产风险扩大 | 每个发布单保存旧快照、变更影响和回滚命令 | 无法在 staging 完成回滚 |

## 9. 研发协作节奏

1. 每周一确认本周目标、依赖和停止条件。
2. 每周三进行接口、Schema 和跨模块风险同步。
3. 每周五完成可运行演示、验收用例更新和风险清单更新。
4. 每个两周迭代结束时只接受“可演示、可回滚、可验收”的增量。
5. 产品、研发、测试、运维共同维护一份未决策项，不在代码中隐式猜测业务规则。

## 10. V1.0 最终验收主链路

新租户能够在一次完整演示中完成：注册/开通 → 创建应用和凭证 → 接入测试事件 → 创建并测试规则 → 发布到目标环境 → 获取同步或流式决策 → 查看风险解释 → 回传业务处置 → 查看用量和账单 → 提交工单并获得受控支持。

任一环节出现异常时，系统都必须能说明失败原因、影响范围、当前状态和回滚/重试方式。
