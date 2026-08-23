# RiskFlow 技术方案设计

本目录用于承接 [产品 PRD](../product-prd/README.md) 对应的系统架构、关键技术决策、接口、数据、安全、部署和验收方案。

> 当前版本：v0.2 设计与实现同步稿  
> 设计基线：控制面模块化单体，在线决策服务与 Flink 数据面独立，多租户通过可信上下文与资源路由贯穿全部技术层。

## 设计原则

1. 产品需求与技术实现一一映射。
2. 控制面与实时数据面解耦。
3. 租户上下文贯穿身份、接口、存储、缓存、消息和计算状态。
4. 所有生产配置版本化、可审计、可回滚。
5. 先定义契约、状态与故障边界，再确定具体组件。
6. 性能、安全和可观测性作为主流程设计，不作为上线前补丁。

## 开发执行入口

跨产品、后端、Flink、前端、测试和 SRE 的阶段计划统一参见 [V1.0 开发计划](../DEVELOPMENT_PLAN.md)。

当前试用入驻的一致性边界参见 [B5-02 试用入驻事务架构](29-trial-onboarding-transaction.md)。

## 文档目录

| 编号 | 技术方案                                                      | 主要内容                                          | 状态               |
| ---: | ------------------------------------------------------------- | ------------------------------------------------- | ------------------ |
|   00 | [设计上下文](00-design-context.md)                            | 现状、目标、约束、术语和需求映射                  | 评审稿             |
|   01 | [目标系统架构](01-target-architecture.md)                     | 系统边界、服务划分、控制面与数据面                | 评审稿             |
|   02 | [多租户架构](02-multi-tenant-architecture.md)                 | TenantContext、隔离、路由与资源池                 | 评审稿             |
|   03 | [身份与权限](03-identity-and-access.md)                       | 登录、SSO、RBAC、令牌和支持会话                   | 评审稿             |
|   04 | [领域与数据模型](04-domain-and-data.md)                       | 领域对象、表结构、索引、分片和生命周期            | 评审稿             |
|   05 | [API 与接入](05-api-and-integration.md)                       | OpenAPI、SDK、Kafka、Webhook、幂等和限流          | 评审稿             |
|   06 | [在线决策引擎](06-online-decision-engine.md)                  | 同步决策、特征、规则、超时和降级                  | 评审稿             |
|   07 | [Flink 流式计算](07-flink-streaming-runtime.md)               | 事件时间、CEP、状态、规则广播和容错               | 评审稿             |
|   08 | [配置与发布](08-configuration-and-release.md)                 | 规则版本、运行档案、审批、灰度和回滚              | 评审稿             |
|   09 | [计量与商业化](09-metering-and-billing.md)                    | 权益、配额、用量账本、对账和账单                  | 评审稿             |
|   10 | [安全与合规](10-security-and-compliance.md)                   | 密钥、加密、审计、数据治理和威胁模型              | 评审稿             |
|   11 | [可观测性与 SRE](11-observability-and-sre.md)                 | 指标、日志、追踪、告警、SLO 和故障管理            | 评审稿             |
|   12 | [部署与迁移](12-deployment-and-migration.md)                  | 环境、发布拓扑、存量迁移、扩缩容和回滚            | 评审稿             |
|   13 | [测试与技术验收](13-testing-and-acceptance.md)                | 单测、集成、契约、性能、安全和灾备验证            | 评审稿             |
|   14 | [SaaS 平台架构与运营模型](14-saas-platform-architecture.md)   | 平台化组织模型、租户生命周期、隔离策略与运营闭环  | 评审稿             |
|   15 | [技术选型方案](15-technology-stack.md)                        | 技术栈决策、候选对比、版本约束与生效门槛          | 评审稿             |
|   16 | [项目目录与模块架构](16-project-structure.md)                 | 当前代码映射、目标目录、模块依赖和迁移顺序        | 评审稿             |
|   17 | [Middleware SDK 使用规范](17-middleware-sdk-policy.md)        | 中间件 SDK 选型、Adapter 边界、生命周期和故障规则 | 已落地基线         |
|   18 | [认证会话边界](18-authentication-session-boundary.md)         | JWT、可信上下文和会话边界                         | 已实现第一阶段     |
|   19 | [权限执行](19-permission-enforcement.md)                      | 服务端权限注解与资源授权                          | 已实现第一阶段     |
|   20 | [策略域实现](20-strategy-domain-implementation.md)            | 策略、规则版本、校验和发布接入                    | 已实现第一阶段     |
|   21 | [发布链路实现](21-release-implementation.md)                  | 快照、Outbox、分发、ACK 和后续补偿                | 已实现第一阶段     |
|   22 | [Outbox Dispatcher](22-outbox-dispatcher.md)                  | Kafka SDK 分发、重试和多实例差距                  | 已实现第一阶段     |
|   23 | [Runtime Command Consumer](23-runtime-command-consumer.md)    | PREPARE/ACTIVATE 消费和 ACK                       | 已实现 Online 链路 |
|   24 | [在线决策 Phase 1](24-online-decision-phase1.md)              | 无状态决策、快照安装和运行时切换                  | 已实现第一阶段     |
|   25 | [Decision Fact 发布](25-decision-fact-publication.md)         | 判定事实发布、幂等与失败边界                      | 已实现第一阶段     |
|   26 | [在线特征与降级](26-online-features-and-degradation.md)       | 在线特征获取、超时与降级策略                      | 已实现第一阶段     |
|   29 | [试用入驻事务](29-trial-onboarding-transaction.md)            | 试用租户入驻的一致性、幂等与补偿                  | 已实现第一阶段     |
|   30 | [Java 数据模型规范](30-java-data-modeling-conventions.md)     | record、定向 Lombok、Entity 与契约边界            | 已落地基线         |
|   31 | [智能风控增强平台](31-advanced-risk-intelligence-platform.md) | 实验、特征、图谱、名单、模型、模板和专属资源架构  | 规划设计稿         |
|  ADR | [架构决策记录](adr/README.md)                                 | 关键方案选择、替代方案和决策依据                  | 持续维护           |

## 推荐设计顺序

1. 先完成 00–03，锁定边界、租户模型和安全上下文。
2. 完成 04–07，定义核心数据、两类决策链路和隔离基线。
3. 完成 14，确认平台化边界、租户生命周期与运维模型。
4. 完成 08–09，定义发布一致性与计量/计费联动。
5. 完成 10–11，补齐安全、治理和运行保障。
6. 完成 12–13，形成可执行的迁移、交付和验收计划。
7. 按 16 的目录边界拆分开发任务，先定契约和依赖方向，再迁移实现。

## 已确定的技术基线

- V1 控制面采用模块化单体，避免过早拆分大量微服务。
- 在线同步决策与 Flink 流式判定独立部署，共享规则快照和事实模型。
- 租户上下文只能由可信认证边界生成，并贯穿 SQL、Redis、Kafka、Flink 与对象存储。
- 标准租户共享 Schema；增强/专属租户通过 ResourceRoute 迁移物理资源。
- 配置采用不可变快照和 PREPARE/ACTIVATE 协议，不再以 MySQL 轮询作为目标方案。
- 判定事实、审计和用量账本采用追加写；跨组件一致性使用 Outbox、回执和幂等补偿。

## 单章完成标准

每章至少包含：

- 目标与非目标
- 产品需求映射
- 当前实现与差距
- 目标架构或处理流程
- 核心接口与数据
- 异常、降级和一致性策略
- 安全与多租户约束
- 性能容量假设
- 方案取舍与 ADR
- 测试及验收标准
- 风险和待决策项
