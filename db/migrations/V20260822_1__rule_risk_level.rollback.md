# V20260822_1 rollback

执行 `db/rollback/V20260822_1__rule_risk_level.sql` 删除新增的 `risk_level` 列。

回滚会丢失独立配置的规则风险等级。回滚前应导出
`tenant_id/app_id/environment_id/rule_id/risk_level`。旧版本运行时继续使用已经发布的不可变快照，
不会因数据库列删除而原地改变。
