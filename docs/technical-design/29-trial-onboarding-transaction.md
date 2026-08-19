# 29. B5-02 试用入驻事务架构

## 29.1 边界

`TrialOnboardingCompletionApplicationService` 是同步用例编排器，复用 identity、entitlement、credential
三个应用边界。Controller 不访问 Mapper；规则执行核心、Flink、Kafka 和 Redis 不参与该事务。

```text
POST complete
  -> 校验 onboarding_task 与四级 Scope
  -> identity: 创建并激活管理员 -> 创建 OWNER -> 绑定角色
  -> entitlement: 创建 tenant_subscription -> 写 entitlement_snapshot
  -> credential: 生成 Secret -> 只存 hash -> 写审计
  -> tenant: PENDING -> TRIAL (row_version CAS)
  -> onboarding_task: IN_PROGRESS -> DONE (row_version CAS)
  -> 提交 MySQL 事务并返回一次性 Secret
```

## 29.2 一致性与幂等

- 所有步骤使用 Spring `REQUIRED` 本地事务，失败统一回滚。
- `tenant_subscription.tenant_id` 唯一约束防止同租户重复订阅。
- 租户和任务使用 `status + row_version` 条件更新，解决并发完成竞争。
- 凭证沿用 `CredentialApplicationService` 的请求审计和 Secret 哈希机制。
- 所有凭证创建入口统一调用 `CredentialScopeCatalog`；当前只允许 `decision.evaluate`、`event.ingest` 和 `event.replay`，禁止由请求自行扩展权限。
- 完成操作不做成功重放，因为 Secret 不允许再次展示；重复请求明确返回 `409`。

## 29.3 数据兼容

本任务不新增表和列。`V20260818_9__trial_plan_baseline.sql` 只安装幂等的 `trial:v1` 套餐。
历史租户不自动补订阅；平台可针对仍为 `PENDING` 的 `TRIAL_SETUP` 任务显式调用完成接口。
已生成的权益以 `entitlement_snapshot.snapshot_json` 为准，后续套餐模板变化不会改写历史快照。

## 29.4 后续异步演进

`B5-03` 使用 Temporal Java SDK 编排 `PRODUCTION_ONLINE`：审批、Kafka/DB/Redis/Flink 资源申请、
运行档案编译、规则首发和多组件 ACK。每个 Activity 必须有幂等键、超时、有限重试和补偿；
不能把这些远程步骤加入 `B5-02` 的数据库事务。
