# P0-RELEASE-A 发布可靠性验收记录

> 状态：`IN_PROGRESS`  
> 目标：发布失败必须在有限时间内收敛，不能长期停留在 `DEPLOYING`，且稳定版本可被安全重新激活。

## 已实现

1. 发布创建时可配置 `ackTimeoutSeconds`、`maxDeploymentAttempts` 和 `autoRollback`，服务端限制在安全范围内。
2. 部署前记录当前活动快照作为稳定源版本；发布单持久化当前阶段、尝试次数、ACK deadline 和最近失败原因。
3. PREPARE/ACTIVATE ACK 失败或超时后按阶段重发幂等命令，达到最大次数后进入 `FAILED`。
4. 开启自动回滚且存在稳定源版本时，创建独立 `ROLLBACK` 发布单，重新执行 PREPARE/ROLLBACK 双阶段协议。
5. Online/Flink 普通命令继续拒绝降版本；只有显式回滚上下文允许准备和激活较低版本。
6. 新增人工回滚 API、`release.rollback` 权限和控制台操作入口。
7. OpenAPI、AsyncAPI、数据库迁移、初始化、回滚说明和 Helm 参数同步完成。

## 已执行门禁

- Java 相关模块编译通过。
- Flink 回滚 fencing、Control 超时重试与自动回滚专项测试通过。
- OpenAPI 客户端重新生成通过。

## 尚待环境验收

1. 在 MySQL 8 空库和存量库执行 `V20260823_4__release_reliability.sql` 两次，验证可重入与权限绑定。
2. 使用真实 Kafka、两个 Online 实例和 Flink Job 注入丢 ACK、重复 ACK、失败 ACK 和乱序 ACK。
3. 验证 PREPARE/ACTIVATE 各自最多执行配置次数，超时发布在 deadline 后被 Reconciler 收敛。
4. 激活新版本后制造部分实例失败，确认回滚发布单将所有运行时恢复到稳定版本。
5. 在 Control 双副本下验证 Reconciler 竞争不会产生重复有效命令或重复回滚发布单。

完成上述门禁后才能将 `P0-RELEASE-A` 更新为 `DONE`。
