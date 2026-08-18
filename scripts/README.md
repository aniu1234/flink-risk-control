# Scripts Layout

当前脚本：

- `infra-smoke.sh`：启动隔离的 Compose 依赖，验证 MySQL Schema、Redis、Kafka Topic 和 ClickHouse 投影表，默认完成后清理。

当前兼容入口仍在 `docs/scripts/`，迁移期间不得删除旧入口。
