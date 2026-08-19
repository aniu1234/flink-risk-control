# V20260819_5 rollback

1. 停止账户恢复接口流量，确认没有正在执行的恢复事务。
2. 归档需要保留的 `ACCOUNT_RECOVERY` 安全事件，再删除这些事件。
3. 执行 `DROP TABLE account_recovery_code;`。
4. 将 `security_event.event_type` 恢复为迁移前枚举。若仍存在 `ACCOUNT_RECOVERY` 数据，MySQL 会拒绝或截断该步骤，因此必须先完成第 2 步。

恢复码只保存不可逆摘要，回滚后无法恢复原文。已撤销的会话与 MFA 因子不会自动重新启用，用户需要重新登录并绑定 MFA。
