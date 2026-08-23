# P0-FLINK-A 动态流式判定实施记录

- 状态：`IN_PROGRESS`
- 范围：Flink SaaS 数据面 P0 主链

## 已实施

- 主输入切换为 `risk.event.ingest.v1` 的可信 `EventEnvelope`。
- 使用 `tenantId/workspaceId/appId/environment/subjectType/subjectIdHash` 作为状态键。
- 按完整 Scope + `eventId` 去重，TTL 默认 24 小时。
- 默认 5 秒乱序 Watermark、60 秒空闲分区检测，已越过 Watermark 的事件进入
  `risk.event.late.v1`，不会继续修改 CEP 状态。
- 六类标准 CEP 使用宽松连续匹配和 `skipPastLastEvent`；异地登录必须真实发生 IP 或位置变化。
- 规则不再从 MySQL 轮询。Flink 消费 `riskflow.config.commands`，校验 Scope、Schema、版本、
  SHA-256 和 Aviator 表达式，再执行 PREPARE/ACTIVATE。
- Broadcast State 以四级 Scope 为 Key；旧命令不能覆盖新版本，PREPARE 失败和未 ACTIVATE
  都不会替换 Last Good Snapshot。
- 每个 Flink Subtask 独立发送 READY/ACTIVE ACK。
- 非法快照命令不会中断作业或污染 Last Good Snapshot；可路由的失败命令返回 `FAILED` ACK，
  无法安全解析 Scope 的毒命令只记录脱敏告警。
- 输出统一为具备稳定决策 ID 的 `DecisionFact`，Kafka Sink 使用 Exactly Once；MySQL、Redis、
  Webhook 副作用退出核心判定 Job。
- 已删除旧 MySQL 规则轮询、MySQL/Redis 直写 Sink 和全局规则广播兼容类；Flink fat jar 不再
  携带 MySQL、Redisson、Temporal 或日志实现依赖。
- 未加载快照不再静默 ALLOW，而是产生 `RUNTIME_SNAPSHOT_UNAVAILABLE` 的显式降级事实。
- 规则风险等级从动作中解耦；控制面新增独立 `risk_level`，发布快照携带等级、优先级和权重。
- 规则定义、规则版本、快照版本查询和唯一键均收紧到四级 Scope，并提供历史快照工作空间
  回填与回滚迁移。

## 已完成静态门禁

- 四级 Scope Key 对同主体的跨租户、跨环境隔离测试。
- Runtime Command Scope、Checksum、Schema、版本和表达式编译测试。
- PREPARE/ACTIVATE、旧版本忽略和 Last Good Snapshot 测试。
- 全部命中规则、最终规则确定性和未加载降级测试。
- EventEnvelope 到标准事件的可信 Scope 保留测试。
- 规则定义与规则版本持久化的 `workspaceId` 隔离测试。

执行结果（2026-08-22）：

- `mvn -pl services/riskflow-control,services/riskflow-online,streaming/riskflow-flink-job -am test`
  通过；Flink Job 7、Streaming Common 2、Control 49、Online 12，相关上游模块同时通过。
- `mvn -pl streaming/riskflow-flink-job -am clean package -DskipTests` 通过，生成精简 fat jar。
- `npm run lint && npm run build` 通过。
- `./scripts/format-check.sh` 与 `git diff --check` 通过。

## 待验收

- 两租户、两环境的真实 Kafka → Flink → DecisionFact 隔离测试。
- Schema 非法 Kafka Record 的隔离 DLQ 与毒消息不中断主作业测试。
- 重复、乱序、迟到事件的 MiniCluster/真实集群状态测试。
- Checkpoint、Savepoint、TaskManager 重启和版本升级恢复。
- Kafka 事务超时、Control ACK 不可用、命令重放和反压故障测试。
- CEP 状态上限、热 Key、租户限流和容量基线。

完成上述门禁后才能把 `P0-FLINK-A` 更新为 `DONE`。
