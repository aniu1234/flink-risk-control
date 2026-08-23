# V20260823_1 回滚说明

## 影响

平台会话使用独立的 `PLATFORM_ADMIN` purpose，且平台跨租户操作在 `audit_log.actor_type` 中使用独立的 `PLATFORM` 身份类型，不再伪装为租户用户。

## 回滚

执行 `db/rollback/V20260823_1__platform_actor_context.sql`。回滚会把 `PLATFORM_ADMIN` 会话降级为 `ADMIN_API`，并先把历史 `PLATFORM` 审计记录降级为 `USER`，因此会损失平台会话和操作者类型信息；回滚前应撤销仍有效的平台会话，审计导出或合规系统如依赖该字段，必须先完成归档。
