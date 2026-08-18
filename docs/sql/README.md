# SQL compatibility directory

该目录仅保留历史兼容副本。数据库权威入口已经迁移到 `db/`：

- 完整 Schema：`db/schema/riskflow_saas_mysql8_full_schema.sql`
- 新库初始化：`db/init/`
- Demo 种子：`db/seed/demo-rule-config.sql`
- 存量升级：`db/migrations/`

后续数据库变更不得继续写入 `docs/sql`。
