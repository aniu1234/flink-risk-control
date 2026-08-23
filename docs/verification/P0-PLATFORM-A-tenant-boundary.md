# P0-PLATFORM-A 平台与租户边界阶段记录

## 结论

平台管理身份已从租户四级 Scope 中拆出。平台租户目录、创建和生命周期治理使用 `PlatformContext` 与 `platform.*` 权限，不再通过任一租户的 `TenantContext` 执行跨租户操作。

当前状态为 `IN_PROGRESS`：代码、契约、迁移与专项单测已补齐；真实 MySQL 迁移和平台/租户双 Token HTTP 越权矩阵仍待环境验收。

## 已实现

- Access Token 显式区分 `actor_type=TENANT|PLATFORM`。
- `PLATFORM_ADMIN` 会话不包含 tenant/workspace/app/environment，创建与刷新时持续校验有效平台角色。
- 请求只生成 `TenantContext` 或 `PlatformContext` 之一，请求结束统一清理。
- `/api/v1/platform/**` 先执行平台身份门禁，再执行 `platform.*` 方法权限；租户路径继续执行四级 Scope 一致性校验。
- 平台前端只接受 `actorType=PLATFORM` 的会话，不再要求工作空间、应用和环境作为登录字段。
- 租户自助仅允许 `PAUSE` 和从 `PAUSED` 执行 `RESUME`；`SUSPEND` 及从 `SUSPENDED/RESTRICTED` 恢复仅允许平台治理身份。
- 平台操作审计写入 `actor_type=PLATFORM`；目标 tenantId 是资源范围，不是操作者作用域。
- OpenAPI 区分平台与租户生命周期操作，并同步生成前端类型。
- `V20260823_1__platform_actor_context.sql` 增加 `PLATFORM_ADMIN` 会话枚举和 `PLATFORM` 审计主体类型，提供数据降级回滚脚本与说明。

## 专项验证

执行：

```bash
mvn -pl services/riskflow-control -am \
  -Dtest=IdentitySessionApplicationServiceTest,TrustedScopeInterceptorTest,PlatformPermissionInterceptorTest,AuditLogWriterTest,TenantLifecycleStateMachineTest \
  -Dsurefire.failIfNoSpecifiedTests=false test
```

结果：16 个专项测试通过，覆盖平台会话无租户 Scope、无平台角色拒绝、平台路径身份门禁、平台权限、平台审计归属及生命周期治理边界。控制面聚合测试共 57 个测试通过。

## 待验收与后续能力

- 在 MySQL 8 执行正向迁移、回滚及存量 `identity_session` 兼容验证。
- 使用 Tenant Token、Platform Token 和无 Token 对平台/租户路径做完整 HTTP 矩阵，确认 401/403/404 语义和安全审计。
- 独立平台 IdP/人员目录尚未实现；当前以已绑定成员完成身份引导，但该成员 Scope 不进入平台 Token。
- `RESTRICT` 需要环境白名单和运行面限流语义；`CLOSE` 需要归档、法务保留、清理周期和双人复核，均保持 planned。
