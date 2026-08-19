# B2-04 决策事实发布验收记录

## 验收结论

- 状态：`DONE`
- 日期：`2026-08-18`
- 范围：可信同步决策、`decision_request`、DecisionFact、事务 Outbox、Kafka 投递、Worker Inbox、事实落库、计量、API 幂等、Outbox 补偿、消费幂等和敏感日志检查。

## 自动化测试

执行：

```bash
mvn -pl contracts,services/riskflow-control,services/riskflow-online,services/riskflow-worker -am install
```

结果：Reactor 构建成功，累计 `48` 个测试，`0` 失败、`0` 错误、`0` 跳过。

| 模块            | 测试数 |
| --------------- | -----: |
| Contracts       |      6 |
| Platform Kernel |      4 |
| Decision Kernel |      3 |
| Control         |     27 |
| Online          |      7 |
| Worker          |      1 |

## 真实链路验收

隔离环境：

- MySQL `8.4`：`127.0.0.1:13323`
- Redis `7.4`：`127.0.0.1:16386`
- Kafka KRaft `8.1.0`：`127.0.0.1:19093`
- Control：`127.0.0.1:18092`
- Online：`127.0.0.1:18093`
- Worker：独立无 Web 进程

结果：

| 场景                       | HTTP/消息      | 数据结果                                                     |
| -------------------------- | -------------- | ------------------------------------------------------------ |
| 首次同步决策               | `200`          | 创建一条 `decision_request` 和一条事实 Outbox                |
| Outbox 投递                | Kafka `+1`     | Outbox 状态更新为 `SENT`                                     |
| Worker 首次消费            | 成功提交位点   | 创建 `decision_fact=1`、`inbox_event=1`、`usage_ledger=1`    |
| 相同请求再次调用           | `200`          | 返回首次决策，不新增事实消息                                 |
| 删除 Outbox 后重复提交事实 | `200`          | 返回 `duplicate=true`、`compensated=true`，补建并投递 Outbox |
| Worker 消费补偿消息        | Kafka 累计 `2` | `inbox_event=2`，事实和计量仍各 `1` 条                       |
| 敏感信息门禁               | 通过           | Kafka Key 和应用日志均不包含原始 `subjectId`                 |

最终计数：Kafka `2` 条消息、`decision_request=1`、`decision_fact=1`、`inbox_event=2`、`usage_ledger=1`。

## 数据库与配置

- 全新数据库入口：`db/init/00-riskflow-schema.sql`、`db/init/10-runtime-compatibility.sql`。
- 验收 fixture：`db/fixtures/B2-04-decision-fact.sql`。
- Control 与 Online 必须配置相同且至少 32 字节的 `RISKFLOW_INTERNAL_SERVICE_ASSERTION`。
- Worker 通过 `DECISION_FACT_WORKER_ENABLED=true` 启用事实消费者。
- 默认业务日志级别为 `INFO`；仅允许在受控环境通过 `RISKFLOW_LOG_LEVEL` 临时调整，避免 MyBatis 输出完整 payload。

fixture 用法：

```bash
mysql -h 127.0.0.1 -u root -p riskflow_saas < db/fixtures/B2-04-decision-fact.sql
```

## 验收期间修复

- 为 Control 和 Worker 隔离 Spring Boot 3 所需的 SLF4J 2.0，避免继承 Flink 数据面的 SLF4J 1.7 后启动失败或日志失效。
- 修正 B2-04 fixture 的凭证 Secret 哈希，使初始化数据与调用示例一致。
- 将 Control 默认业务日志级别从 `DEBUG` 调整为可配置的 `INFO`，防止 MyBatis 参数日志泄漏 DecisionFact payload。
