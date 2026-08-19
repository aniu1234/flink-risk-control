# B2-03 事件接入与校验验收记录

## 验收结论

- 状态：`DONE`
- 日期：`2026-08-18`
- 范围：可信事件信封、v1 语义校验、非法事件留档、重复事件幂等、查询、修正重放、Outbox、Kafka 投递和敏感日志检查。

## 自动化测试

执行：

```bash
mvn -pl contracts,services/riskflow-control,services/riskflow-online -am install
```

结果：Reactor 构建成功，累计 `38` 个测试，`0` 失败、`0` 错误、`0` 跳过。

新增回归场景验证缺失 `eventType` 时返回 `EVENT_TYPE_REQUIRED`，校验器不再抛出空指针异常。

## 真实链路验收

隔离环境：

- MySQL `8.4`：`127.0.0.1:13322`
- Redis `7.4`：`127.0.0.1:16385`
- Kafka KRaft `8.1.0`：`127.0.0.1:19092`
- Control：`127.0.0.1:18090`
- Online：`127.0.0.1:18091`

结果：

| 场景                  | HTTP  | 数据与消息结果                                                       |
| --------------------- | ----- | -------------------------------------------------------------------- |
| 合法 LOGIN 事件       | `202` | `event_ingest=OK`，Outbox `SENT`，Kafka `+1`                         |
| 相同事件重复接入      | `200` | 返回 `DUPLICATE`，不新增 Outbox/Kafka 消息                           |
| 金额为负的 ORDER 事件 | `422` | `event_ingest=INVALID`，错误码 `ORDER_AMOUNT_INVALID`，不创建 Outbox |
| 查询非法事件          | `200` | 返回 `INVALID` 且可重放                                              |
| 伪造 app 作用域       | `403` | 可信 CredentialScope 拒绝越权                                        |
| 修正金额后重放        | `202` | 更新为 `OK/REPLAY`，新增一条 Outbox 和 Kafka 消息                    |

最终计数：Kafka `2` 条消息、`event_ingest` `2` 行、`outbox_event` `2` 行。Kafka Key 和应用日志均未出现原始 `subjectId`。

## 数据库与配置

- 全新数据库入口：`db/init/00-riskflow-schema.sql`、`db/init/10-runtime-compatibility.sql`。
- 存量库迁移：`db/migrations/V20260818_7__outbox_aggregate_idempotency.sql`。
- 回滚说明：`db/migrations/V20260818_7__outbox_aggregate_idempotency.rollback.md`。
- 验收 fixture：`db/fixtures/B2-03-event-ingest.sql`。
- Control 与 Online 必须配置同一个 `RISKFLOW_INTERNAL_SERVICE_ASSERTION`，生产值不得为空且不得提交到仓库。

fixture 用法：

```bash
mysql -h 127.0.0.1 -u root -p riskflow_saas < db/fixtures/B2-03-event-ingest.sql
```

## 验收期间修复

- 统一 canonical Outbox 字段、状态和聚合幂等索引，移除初始化脚本对旧字段的反向兼容污染。
- 关闭 MyBatis `StdOutImpl`，防止 SQL 参数输出完整事件 payload。
- 补齐 Control 内部服务断言环境变量映射。
- 为事件查询与重放显式声明 PathVariable/RequestParam 名称。
- 修复 JDK HttpClient 在 GET 无原始 Header 时复制空 Header 数组的问题。
