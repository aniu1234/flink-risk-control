# B2-06 主链验收记录

- 任务 ID：`B2-06`
- 状态：`DONE`
- 验收日期：`2026-08-18`
- 基线：Java 17、Spring Boot 3.2、MySQL 8.4、Redis 7.4、Kafka KRaft 8.1
- 验收范围：同步 Decision API、可信 Scope、Redis 幂等与热特征、Outbox、Kafka、Worker、事实和计量落库

## 验收结论

B2 同步决策主链退出门禁通过。验收使用全新隔离数据库、两个租户、两套凭证、两个 Online 实例和独立配置主题，未通过测试旁路注入 Runtime Snapshot。

| 场景           | 结果 | 证据                                                                                                              |
| -------------- | ---- | ----------------------------------------------------------------------------------------------------------------- |
| 并发幂等       | PASS | 同一租户、同一 `requestId` 发起 16 个并发请求，全部返回原始 `decisionId`，数据库仅有 1 条决策事实                 |
| 原响应重放     | PASS | 使用相同 `requestId` 和不同 `decisionId` 重放，仍返回首次决策                                                     |
| Scope 隔离     | PASS | 两个租户可使用相同 `requestId` 分别得到自己的决策                                                                 |
| Scope 越权     | PASS | 租户 A 凭证声明租户 B Scope 时返回 HTTP 403                                                                       |
| Redis 正常特征 | PASS | 租户隔离 Key 命中特征版本 `feature-b206-v1`，正常决策不降级                                                       |
| Redis 特征缺失 | PASS | `FAIL_CLOSED` 返回 `BLOCK`，`degraded=true`，`fallbackReason=FEATURES_MISSING`                                    |
| 完整事实链     | PASS | `decision_request -> outbox_event -> Kafka -> inbox_event -> decision_fact -> usage_event` 可按租户与业务主键追踪 |
| P95 门禁       | PASS | 100 个独立同步决策的 P95 为 `2.440ms`，低于 `200ms` 门禁                                                          |

## 数据基数

异步链路在 120 秒验收窗口内完成收敛：

| 数据对象           | 数量 | 状态       |
| ------------------ | ---: | ---------- |
| `decision_request` |  114 | 唯一请求   |
| `outbox_event`     |  114 | `SENT`     |
| `decision_fact`    |  114 | 已落库     |
| `inbox_event`      |  114 | `CONSUMED` |
| `usage_event`      |  114 | 已计量     |

114 条事实由 1 条并发幂等决策、2 条双租户隔离决策、1 条降级决策、10 条预热决策和 100 条基准决策组成。重放请求和越权请求均未新增事实。

## 延迟基准

- 拓扑：本机单实例 Control、Worker、Online A、Online B；单节点 MySQL、Redis、Kafka。
- 采样：10 次预热后，串行执行 100 个唯一同步决策。
- 数据：Redis 热特征已预置，规则为单条数值比较。
- 测量：客户端端到端 HTTP `time_total`，单位毫秒。

| 样本 |     Min |     Avg |     P95 |     P99 |     Max |         门禁 |
| ---: | ------: | ------: | ------: | ------: | ------: | -----------: |
|  100 | 1.789ms | 2.061ms | 2.440ms | 2.602ms | 2.635ms | P95 <= 200ms |

该结果仅证明当前本地隔离基准满足 B2 功能门禁，不等同于生产容量认证，也不替代并发 1000、10k EPS、长稳、故障注入和多实例压测。

## Fixture

双租户验收数据已整理到：

```text
db/fixtures/B2-06-mainline.sql
```

使用方式：

```bash
mysql -h 127.0.0.1 -u root -p riskflow_saas < db/fixtures/B2-06-mainline.sql
```

该文件仅用于全新本地或 CI 验收数据库，不是生产迁移。回滚时应销毁并重建隔离数据库，不应在共享环境直接执行批量删除。

## 验收期间修正

首次运行的功能、基数和性能断言均已通过，但最终追踪 SQL 错把 `decision_id` 视为 `decision_request` 字段。查询已改为通过 `decision_fact.decision_request_id` 关联请求，再通过 `decision_fact.decision_id` 关联 Outbox；修正后完整复跑通过，业务实现未发生变更。

## 后续风险

- Worker 在 114 条事件下可在门禁窗口内最终一致，但批量消费吞吐和收敛时延仍需在稳定性阶段专项压测与优化。
- Runtime ACK 的正式发布流程应通过 Control 创建 Release；本验收直接投递激活命令，因此 ACK 返回 401 后消费者退出，仅用于一次性隔离验收。
- 生产门禁仍需补齐 OpenTelemetry 指标、容量模型、多副本协调、Broker/Redis/MySQL 故障注入和长稳测试。
