# Infrastructure Layout

基础设施当前实现：

- `docker/compose.yaml`：MySQL、Redis、Kafka KRaft、ClickHouse、Kafka UI 和 Adminer 本地编排。
- `clickhouse/init/`：Analytics 投影表初始化。
- `kafka/init-topics.sh`：契约 Topic、DLQ 和 Flink 兼容 Topic 的幂等初始化。
- `helm/riskflow/`：Kubernetes 应用 Chart，覆盖四个后端工作负载、Gateway API、弹性与可选 FlinkDeployment。
- MySQL 初始化统一挂载 `db/init`，不再依赖 `docs/sql`。

Helm 应用编排已进入 implemented；容器镜像流水线、OpenTelemetry Collector、Terraform、生产 values 和集群部署验证仍处于 planned 状态。

本地依赖 Smoke：

```bash
bash scripts/infra-smoke.sh
```

脚本使用独立 `riskflow-b006` Compose project，默认验证完成后删除临时容器和卷。设置 `KEEP_RUNNING=1` 可保留环境继续联调。
