# RiskFlow V1 开发实施计划

> 版本：v1.0 目标：在保持可回滚的前提下，把当前 Flink Demo 演进为模块化 SaaS 风控平台。

## 1. 实施状态

| 阶段    | 目标                       | 状态   | 产出                                                   |
| ------- | -------------------------- | ------ | ------------------------------------------------------ |
| Phase 0 | Agent 约束、目录和依赖基线 | 已完成 | `AGENTS.md`、新 Maven 模块、包边界                     |
| Phase 1 | 契约、规则内核和租户上下文 | 进行中 | 契约、内核、租户边界和首批单元测试已落地               |
| Phase 2 | 控制面模块化单体           | 进行中 | Tenant 聚合首个纵切已落地，继续 IAM、Strategy、Release |
| Phase 3 | 在线同步决策               | 待开始 | Snapshot、Feature、Idempotency、Decision API           |
| Phase 4 | Flink 数据面升级           | 待开始 | Tenant Key、State、CEP、Fact Event、DLQ                |
| Phase 5 | Worker、投影和计量         | 待开始 | Fact Writer、ClickHouse、Usage、Webhook                |
| Phase 6 | 前端和运营闭环             | 待开始 | Console、发布灰度、处置、账单和审计                    |
| Phase 7 | 性能、安全、迁移和上线     | 待开始 | 压测、灾备、观测、灰度和回滚                           |

## 2. Phase 0 已实施内容

1. 建立仓库级 `AGENTS.md`，固定技术选型、代码分层、测试门禁和提交规范。
2. 将源码从 Demo 平铺结构迁移为 `contracts / libs / streaming / services`。
3. 拆出 `riskflow-contracts`、`riskflow-decision-kernel`、`riskflow-platform-kernel`、`riskflow-streaming-common`。
4. 将 Flink Job 迁移到 `streaming/riskflow-flink-job`，控制面迁移到 `services/riskflow-control`。
5. 将事件、风险结果、规则、Kafka 和 Redis 包名按责任边界重命名。
6. Maven 根聚合切换到新目录，默认编译基线切换到 Java 17。

## 3. Phase 1：契约与内核

### 已实施

- `P1-01` 已建立 `EventEnvelope`、`DecisionRequest`、`DecisionFact`、`RuntimeProfile` 和稳定错误码。
- `P1-03` 已建立 `RuleCompiler`、`CompiledRule`、`RuleRuntime`、`DecisionExplanation`，并提供 Aviator 适配实现。
- `P1-04` 已建立可信 `TenantContext`、统一 ID 工厂和租户作用域幂等键。
- `P1-05` 已补齐契约校验、租户边界、幂等键和 Aviator 编译/执行测试，待执行验证。

### 待实施任务

- `P1-02` 建立 OpenAPI、AsyncAPI、JSON Schema 目录和兼容性检查。
- `P1-05` 扩展跨模块契约、租户隔离和消息重复场景测试，并执行模块构建验证。

### 完成标准

- Online/Flink 可以依赖同一规则内核，但不依赖控制面数据库。
- 同一输入、同一 RuntimeProfile 版本得到确定性结果。
- 无租户上下文、版本不兼容和非法事件都能快速失败。

## 4. Phase 2：控制面

### 已实施：Tenant 聚合首个纵切

- 对齐目标 Schema 的 `tenant` 表，保留状态、隔离级别、等级和审计字段。
- 提供 `POST /api/v1/tenants` 创建租户和 `GET /api/v1/tenants/{tenantId}` 查询租户。
- 使用 `TenantApplicationService` 编排领域校验、ID 生成、事务写入和 DTO 映射。
- 使用 26 位 ID 匹配目标 Schema 的 `CHAR(26)` 主键约束。
- 接入 `Workspace` 聚合，所有查询使用 `tenantId + workspaceId` 双重范围条件。
- 提供 `POST /api/v1/tenants/{tenantId}/workspaces` 和对应查询 API。
- 接入 `Application` 和 `app_environment`，所有查询分别使用租户、工作空间和应用范围条件。
- 提供 Application、Environment 创建与查询 API，形成运行资源层级。
- 接入平台用户与租户成员关系，创建成员时复用或创建用户并在同一事务内绑定租户。
- 提供 `POST /api/v1/tenants/{tenantId}/members` 和成员范围查询 API；密码登录、Token 签发留到下一步认证纵切。
- 接入租户角色和权限点创建，角色与权限均强制绑定租户范围。
- 提供租户级 RBAC 基础 API，角色、权限、成员角色和角色权限关系均已建立。
- 关系写入前校验所有对象属于同一租户，并支持工作空间、应用和环境范围授权。

### 后续任务

按领域在 `services/riskflow-control` 内实施：

1. `identity`：登录、API Key、Token、RBAC 和支持会话。
2. `tenant`：Tenant、Workspace、Application、Environment、ResourceRoute。
3. `strategy`：策略、规则、特征、校验和草稿。
4. `release`：编译、快照、审批、PREPARE/ACTIVATE、灰度和回滚。
5. `riskops`：命中、处置、复核、Case 和审计。
6. `metering`、`notification`、`audit`：用量、通知和治理闭环。

完成标准：领域边界、租户过滤、审计和事务 Outbox 均可独立验收；仍以一个控制面进程发布。

## 5. Phase 3：在线决策

- 创建 `services/riskflow-online`，实现认证上下文、幂等、路由、快照、特征、规则执行和事实发布。
- 先支持单次同步决策，再接入 Redis 热特征和多版本 RuntimeProfile。
- 事实发布必须 Kafka ACK 或 Outbox 落盘；禁止“返回成功但事实丢失”。
- 增加 P95/P99、超时、降级、重复请求和快照回滚验收。

## 6. Phase 4：Flink 数据面

- 将现有三类事件接入统一 EventEnvelope。
- 按 `tenantId + subjectId` 建立 Key、状态 TTL、Watermark 和窗口策略。
- 规则从控制面发布的不可变快照加载，Flink 不再轮询控制面 MySQL。
- 输出统一 `risk.decision.fact.v1`，异常事件进入租户可追踪 DLQ。
- 完成 checkpoint/savepoint、重启恢复、乱序、重复和重放测试。

## 7. Phase 5-7：投影、运营与上线

| 阶段    | 关键任务                                                                   | 上线门禁                     |
| ------- | -------------------------------------------------------------------------- | ---------------------------- |
| Phase 5 | Fact Writer、MySQL 幂等落库、ClickHouse 投影、Usage Ledger、Webhook Worker | 事实对账、重复消费、DLQ 重放 |
| Phase 6 | Console 页面、发布灰度、风险处置、审计和账单                               | 端到端业务验收、权限验收     |
| Phase 7 | OTel、压测、故障演练、数据迁移、灰度发布和回滚                             | SLO、RTO/RPO、安全和回滚门禁 |

## 8. 每个任务的实施模板

每个开发任务必须包含：

1. 目标和非目标。
2. 所属模块、依赖模块和禁止依赖。
3. API/Event/DB 变更。
4. 租户隔离、幂等、重试和降级策略。
5. 单元、集成、契约和故障测试。
6. 可观测指标、日志字段和告警。
7. 文档、迁移脚本和回滚方式。
8. 一个符合 `AGENTS.md` 的独立提交。

## 9. 当前下一步

优先实施 `P1-01` 到 `P1-04`，暂不扩展更多业务页面。契约、租户上下文和规则内核是在线服务与 Flink 同时演进的共同底座，先固定它们可以减少后续返工。
