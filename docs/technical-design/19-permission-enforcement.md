# 19. 权限执行链

- 控制器或方法通过 `@RequirePermission("domain.action")` 声明权限，不在 Controller 中手写角色判断。
- `PermissionInterceptor` 只使用认证过滤器产生的 `TenantContext`，不接受请求体、查询参数或租户 Header 作为身份依据。
- 授权查询沿 `tenant_member -> tenant_member_role -> tenant_role_permission -> tenant_permission` 进行，并校验关系有效期、租户归属和 workspace/app/environment 作用域。
- `DENY` 权限优先于 `ALLOW`，没有匹配权限时默认拒绝。
- 当前版本先以 MySQL 查询保证语义正确；后续使用 Redisson SDK 缓存编译后的权限快照，并通过权限变更事件失效缓存。
