# B1-03 有效权限与服务端菜单验证

验证日期：2026-08-18

## 验证范围

- 当前 Scope 下的成员、角色、角色权限和权限点批量聚合。
- 同一权限码同时命中 `ALLOW`、`DENY` 时由 `DENY` 覆盖。
- 服务端菜单仅返回当前有效权限允许访问的资源。
- OpenAPI 1.4 中 `/v1/me/access`、`CurrentAccessView`、`MenuItem` 契约可解析。
- MySQL 8.4 权限唯一键迁移可重复执行，并支持相同权限码的 `ALLOW`、`DENY` 记录共存。

## 执行结果

```text
mvn -pl services/riskflow-control -am test
Tests run: 14, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

```text
OpenAPI 1.4.0 access contract OK
```

```text
key_columns
tenant_id,permission_code,effect

coexist_rows
2
```

数据库迁移 `V20260818_5__permission_deny_priority.sql` 在同一数据库连续执行两次均成功。

## 结论

B1-03 验收通过。权限授权与菜单下发共享同一有效权限快照，拒绝规则优先级和数据库约束保持一致。
