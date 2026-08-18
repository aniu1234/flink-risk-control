# V20260818_5 rollback

该迁移仅放宽 `tenant_permission` 的唯一键，使同一租户、权限码可以各保存一条 `ALLOW` 和 `DENY` 定义，不修改现有数据。

## 应用回滚

先回滚控制面应用版本。旧版本仍可读取迁移后的表结构，因此通常不需要立即回滚数据库索引。

## 可选数据库回滚

恢复旧唯一键前，必须先确认并处理同一 `(tenant_id, permission_code)` 下同时存在的 `ALLOW`、`DENY` 记录，否则建索引会失败。完成数据归并后执行：

```sql
ALTER TABLE tenant_permission
  DROP INDEX uk_tenant_permission_code,
  ADD UNIQUE KEY uk_tenant_permission_code (tenant_id, permission_code);
```

生产环境应优先保留新索引，避免在应用回滚期间破坏已经录入的拒绝规则。
