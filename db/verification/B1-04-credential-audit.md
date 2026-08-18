# B1-04 应用凭证与审计验证

验证日期：2026-08-18

## 验证范围

- 凭证创建时明文 Secret 只在响应出现，数据库仅保存 SHA-256 哈希。
- 普通凭证 DTO 不包含 Secret 字段。
- 凭证轮换替换 Secret 哈希并写入轮换记录和审计记录。
- 凭证吊销写入操作者、原因、请求链路和状态快照审计。
- URL Scope 必须与可信 `TenantContext` 完全一致。
- 重复敏感请求不会再次生成或展示 Secret。
- OpenAPI 1.5 凭证创建、列表、轮换和吊销契约可解析。
- MySQL 8.4 审计幂等迁移可重复执行。

## 执行结果

```text
mvn -pl services/riskflow-control -am test
Tests run: 18, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

其中控制面凭证测试：

```text
CredentialApplicationServiceTest
Tests run: 4, Failures: 0, Errors: 0, Skipped: 0
```

```text
OpenAPI 1.5.0 credential contract OK
```

数据库迁移 `V20260818_6__credential_audit_idempotency.sql` 连续执行两次成功：

```text
key_columns
tenant_id,operation,request_id

accepted_rows
1

duplicate audit request rejected
```

## 结论

B1-04 验收通过。凭证 Secret 的一次展示、哈希持久化、Scope 隔离、并发保护、请求幂等和敏感操作审计形成完整闭环。
