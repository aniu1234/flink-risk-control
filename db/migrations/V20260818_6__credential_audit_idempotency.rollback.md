# V20260818_6 rollback

该迁移为敏感操作审计增加 `(tenant_id, operation, request_id)` 唯一键，用于阻止同一个请求重复创建或轮换 Secret，不修改业务数据。

应用版本回滚后，可按需移除索引：

```sql
ALTER TABLE audit_log DROP INDEX uk_audit_tenant_operation_request;
```

保留该索引与旧应用兼容，建议默认不回滚数据库约束。
