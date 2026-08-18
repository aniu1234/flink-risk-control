# riskflow-analytics

状态：Phase 1 implemented。

当前能力：

- 使用 Kafka 官方 Java SDK消费 `risk.decision.fact.v1`。
- 使用 ClickHouse 官方 JDBC 0.9.8 写入 `ReplacingMergeTree` 投影。
- 提供按 `tenant/workspace/app/environment` 隔离的决策汇总 API。
- 查询通过 `argMax` 对重复投影进行逻辑去重；ClickHouse 不作为在线决策权威源。
- 有界重试失败后写入 `risk.analytics.projection.dlq.v1`。

Paimon、S3 冷归档、复杂语义层和自定义报表仍为 planned。

启动前设置 `ANALYTICS_PROJECTION_ENABLED=true`，默认端口为 `8093`。
