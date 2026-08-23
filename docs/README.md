# RiskFlow 文档总入口

本目录是项目文档的统一入口。当前实现状态以研发执行计划和技术实现章节为准；数据库、基础设施与开发脚本分别从仓库根目录的 `db/`、`infra/`、`scripts/` 使用。

## 主文档入口

| 入口                                                                           | 定位                                             | 适用场景                       |
| ------------------------------------------------------------------------------ | ------------------------------------------------ | ------------------------------ |
| [产品 PRD](product-prd/README.md)                                              | 产品范围、用户、场景、功能、验收和路线           | 产品评审、需求分析、验收准备   |
| [技术方案](technical-design/README.md)                                         | 目标 SaaS 架构、领域模型、安全、部署、测试和 ADR | 架构设计、研发实施、技术评审   |
| [Java 数据模型规范](technical-design/30-java-data-modeling-conventions.md)     | record、定向 Lombok、Entity 与契约边界           | Java 建模、代码评审、契约演进  |
| [智能风控增强产品](product-prd/17-advanced-risk-platform.md)                   | 实验、特征、图谱、名单、模型、模板与专属交付     | 产品规划、方案评审、版本排期   |
| [智能风控增强架构](technical-design/31-advanced-risk-intelligence-platform.md) | 增强能力的数据闭环、服务边界和资源编排           | 架构设计、研发拆分、技术评审   |
| [研发执行计划](DEVELOPMENT_PLAN.md)                                            | 带任务 ID、状态、产物和验收标准的唯一执行看板    | 迭代排期、任务执行、版本验收   |
| [可售卖 SaaS 就绪路线](SAAS_COMMERCIAL_READINESS.md)                           | 商业闭环、P0 顺序和首批付费试点退出标准          | 商业化排期、销售就绪、试点评审 |
| [开发与接入指南](guides/README.md)                                             | 已实现能力的开发边界、接口和端到端示例           | 后端开发、租户接入、联调       |
| [控制台使用指南](guides/console-operations.md)                                 | 控制台模块、权限、作用域和操作说明               | 租户成员、风险运营、平台人员   |
| [开发者快速接入](guides/developer-quickstart.md)                               | 入驻、凭证和在线决策最短链路                     | SDK/API 接入、环境联调         |
| [典型风控案例](guides/typical-risk-scenarios.md)                               | 登录、秒杀、营销和资金风控页面接入模板           | 产品设计、业务接入、联调验收   |
| [初始 Flink 架构说明](ARCHITECTURE.md)                                         | Flink 兼容运行时的链路和本地调试资料             | Flink 排障、兼容维护           |
| [部署说明](DEPLOY.md)                                                          | 当前 Flink Job 的打包、依赖和提交方式            | 本地/测试环境部署              |

## 目录边界

```text
docs/
├── product-prd/          产品目标与需求主文档
├── technical-design/     目标技术架构、项目目录与 ADR
├── guides/               已实现能力的开发与接入指南
├── DEVELOPMENT_PLAN.md   研发执行计划
├── SAAS_COMMERCIAL_READINESS.md 可售卖 SaaS 门禁
├── ARCHITECTURE.md       初始 Flink 兼容架构说明
├── DEPLOY.md             当前 Job 部署说明
└── sql/                  历史 SQL 兼容副本，不作为新环境入口
```

## 数据库脚本口径

| 入口                                                             | 定位                               | 使用方式               |
| ---------------------------------------------------------------- | ---------------------------------- | ---------------------- |
| [数据库入口](../db/README.md)                                    | 初始化、迁移、回滚、种子和验收记录 | 所有新环境与数据库变更 |
| [完整 Schema](../db/schema/riskflow_saas_mysql8_full_schema.sql) | V1 SaaS MySQL 8 完整模型           | 领域设计、初始化和评审 |
| [初始化目录](../db/init/00-riskflow-schema.sql)                  | Docker 空库初始化入口              | 本地和测试环境启动     |

`docs/sql/` 仅保留历史兼容资料。产品和技术文档引用数据库表时，以 `db/schema/` 为准；迁移和回滚必须进入 `db/migrations/` 与 `db/rollback/`。

## 本地工具入口

- 基础设施说明：`infra/README.md`
- Docker Compose：`docker compose --env-file infra/docker/.env.example -f infra/docker/compose.yaml up -d`
- 隔离 Smoke：`bash scripts/infra-smoke.sh`
- Kafka Topic 初始化：`infra/kafka/init-topics.sh`

## 文档维护规则

1. 产品变更先更新 `product-prd/`，再同步技术方案和开发计划。
2. 目标架构变更先提交 `technical-design/adr/`，再同步对应技术章节。
3. 文档必须用 `implemented / in progress / planned` 区分实现状态，禁止将已实现能力继续标记为下一阶段。
4. 新增文档必须从本页或对应子目录 README 建立入口。
5. 移动 SQL、脚本或部署文件时，必须同步更新根 README、架构说明、部署说明和 Docker 挂载路径。
