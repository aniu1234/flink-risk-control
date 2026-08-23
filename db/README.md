# Database Layout

数据库唯一权威入口：

- `schema/riskflow_saas_mysql8_full_schema.sql`：完整 SaaS 基线 Schema。
- `init/00-riskflow-schema.sql`：新建本地数据库时首先执行。
- `init/10-runtime-compatibility.sql`：将历史 Schema 对齐当前控制面字段。
- `init/20-runtime-support.sql`：创建运行时快照内容和 ACK 表。
- `init/70-release-reliability.sql`：补齐发布 ACK deadline、有限重试、自动回滚字段与权限。
- `seed/demo-rule-config.sql`：可选 Demo 数据，不参与默认初始化。
- `fixtures/`：按任务维护的验收数据，只能显式导入，不参与默认初始化。
- `migrations/`：已有数据库升级脚本。
- `rollback/`：迁移回滚说明。
- `verification/`：数据库初始化、迁移和回滚演练记录。

本地初始化：

```bash
docker compose --env-file infra/docker/.env.example -f infra/docker/compose.yaml up -d
```

`db/init` 只能用于空数据库。已有数据库禁止重新执行初始化目录，必须按版本执行 `db/migrations`。

验收 fixture 不得挂载到生产初始化目录。B2-02 可信 Scope 验收数据见
[`fixtures/B2-02-trusted-scope.sql`](fixtures/B2-02-trusted-scope.sql)。

最近一次空库验收：[B0-03 Empty Database Initialization Record](verification/B0-03-empty-database-init.md)。

最近一次存量迁移与回滚验收：[B0-04 Existing Database Migration and Rollback Record](verification/B0-04-existing-database-migration-rollback.md)。
