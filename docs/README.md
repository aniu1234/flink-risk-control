# RiskFlow 文档总入口

本目录是项目文档、部署资料、数据库脚本和开发工具的统一入口。阅读时先区分“当前实现”和“目标 SaaS 设计”，不要用目标设计文档直接替代当前 Demo 的启动方式。

## 主文档入口

| 入口 | 定位 | 适用场景 |
|---|---|---|
| [产品 PRD](product-prd/README.md) | 产品范围、用户、场景、功能、验收和路线 | 产品评审、需求分析、验收准备 |
| [技术方案](technical-design/README.md) | 目标 SaaS 架构、领域模型、安全、部署、测试和 ADR | 架构设计、研发实施、技术评审 |
| [开发计划](DEVELOPMENT_PLAN_IMPLEMENTATION.md) | 分阶段实施任务、目录重构、验收门禁和提交边界 | 迭代排期、任务拆分、版本发布 |
| [当前架构说明](ARCHITECTURE.md) | 当前 Flink Demo 的模块、运行链路和本地启动 | 现状理解、Demo 排障、兼容维护 |
| [部署说明](DEPLOY.md) | 当前 Flink Job 的打包、依赖和提交方式 | 本地/测试环境部署 |

## 目录边界

```text
docs/
├── product-prd/          产品目标与需求主文档
├── technical-design/     目标技术架构、项目目录与 ADR
├── AGENTS.md             Agent 和协作者统一工程约束
├── DEVELOPMENT_PLAN.md   研发执行计划
├── ARCHITECTURE.md       当前 Demo 架构说明
├── DEPLOY.md             当前 Job 部署说明
├── docker/               本地 Docker Compose 编排
├── scripts/              本地启动和事件模拟脚本
└── sql/                  当前初始化脚本与目标 SaaS Schema
```

## 数据库脚本口径

| 文件 | 定位 | 使用方式 |
|---|---|---|
| [docs/sql/init.sql](sql/init.sql) | 当前 Demo 最小初始化表 | 本地兼容启动 |
| [docs/sql/riskflow_saas_mysql8_full_schema.sql](sql/riskflow_saas_mysql8_full_schema.sql) | V1 SaaS 目标完整 Schema | 领域设计、迁移和 staging 评审 |

产品和技术文档引用数据库表时，以 `riskflow_saas_mysql8_full_schema.sql` 为目标模型；现有 Demo 代码仍可使用 `init.sql`，两者不应混用。

## 本地工具入口

- Docker Compose：`docker compose -f docs/docker/docker-compose.yml up -d`
- 依赖启动脚本：`./docs/scripts/docker-start.sh start`
- 事件模拟器：`./docs/scripts/event-simulator.sh all user_001`

## 文档维护规则

1. 产品变更先更新 `product-prd/`，再同步技术方案和开发计划。
2. 目标架构变更先提交 `technical-design/adr/`，再同步对应技术章节。
3. 当前 Demo 行为和目标 SaaS 行为不一致时，分别维护，不用模糊措辞掩盖差异。
4. 新增文档必须从本页或对应子目录 README 建立入口。
5. 移动 SQL、脚本或部署文件时，必须同步更新根 README、架构说明、部署说明和 Docker 挂载路径。
