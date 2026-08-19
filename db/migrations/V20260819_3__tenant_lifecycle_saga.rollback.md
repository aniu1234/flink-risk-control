# V20260819_3 rollback

1. 停止 `riskflow-tenant-lifecycle` Worker 和控制面生命周期调度器，确认不存在 `IN_PROGRESS` 的 `TENANT_LIFECYCLE` 任务。
2. 将仍为 `SUSPENDED` 的凭证和 `MAINTENANCE` 的环境按 `tenant_lifecycle_resource_snapshot` 人工恢复，保留审计记录。
3. 确认 `onboarding_task`、`onboarding_progress` 中不存在 `TENANT_LIFECYCLE` 数据，并确认 `api_credential` 中不存在 `SUSPENDED` 数据。
4. 删除 `tenant_lifecycle_resource_snapshot` 表。
5. 将两个 `task_type` ENUM 恢复为 `TRIAL_SETUP,PRODUCTION_ONLINE,SECURITY_HARDEN,COMPLIANCE_AUDIT`。
6. 将 `api_credential.status` ENUM 恢复为 `ACTIVE,ROTATING,EXPIRED,REVOKED`。

该迁移的回滚包含业务状态恢复，禁止在未完成第 2、3 步时直接执行 DDL。
