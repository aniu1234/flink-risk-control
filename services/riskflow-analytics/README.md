# riskflow-analytics

状态：Phase 1 implemented。

当前能力：

- 使用 Kafka 官方 Java SDK消费 `risk.decision.fact.v1`。
- 使用 ClickHouse 官方 JDBC 0.9.8 写入 `ReplacingMergeTree` 投影。
- 提供按 `tenant/workspace/app/environment` 隔离的集群内部决策汇总 API。
- 内部 API 需要 `ANALYTICS_INTERNAL_API_TOKEN`，且四个可信 Scope Header 必须与路径完全一致；未配置 Token 时查询接口返回 `503`。
- 查询通过 `argMax` 对重复投影进行逻辑去重；ClickHouse 不作为在线决策权威源。
- 有界重试失败后写入 `risk.analytics.projection.dlq.v1`。

Paimon、S3 冷归档、复杂语义层和自定义报表仍为 planned。

启动前设置 `ANALYTICS_PROJECTION_ENABLED=true` 和随机的 `ANALYTICS_INTERNAL_API_TOKEN`，默认端口为 `8093`。查询入口为 `/internal/v1/analytics/**`，Helm Gateway 不再将 Analytics 直接暴露到公网；面向租户的查询必须经控制面权限校验后代理（planned）。
