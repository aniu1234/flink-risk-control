# Infrastructure Layout

基础设施当前实现：

- `docker/compose.yaml`：MySQL、Redis、Kafka KRaft、ClickHouse、Kafka UI 和 Adminer 本地编排。
- `clickhouse/init/`：Analytics 投影表初始化。
- MySQL 初始化统一挂载 `db/init`，不再依赖 `docs/sql`。

Kubernetes、Gateway API、OpenTelemetry Collector、Helm 和 Terraform 仍处于 planned 状态。
