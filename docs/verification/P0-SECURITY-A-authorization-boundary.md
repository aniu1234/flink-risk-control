# P0-SECURITY-A SaaS 授权边界验收记录

## 状态

`IN_PROGRESS`。代码、契约、前端与专项单元测试已完成；真实 MySQL 迁移、平台/租户双 Token HTTP 越权矩阵和内部回调联调尚未执行，因此不得标记为 `DONE`。

## 已实现

1. 成员与 RBAC：成员读写、激活、角色读写、权限创建和角色分配均声明显式租户权限；试用 Owner 基线补齐对应权限。
2. 可信操作人：外部租户写接口不再接收 `X-Operator-Id`，审计操作人统一来自验证后的 `TenantContext`；平台入驻与套餐治理来自 `PlatformContext`。
3. 平台与租户职责：全局套餐版本、租户权益覆盖迁移到 `/api/v1/platform/**` 和 `platform.entitlement.read/write`；租户控制台仅展示用量和生效配额，平台控制台提供套餐及覆盖管理。
4. Analytics：公网 `/api/v1/**` 查询入口下线，改为 `/internal/v1/analytics/**`；内部 Bearer Token 与四级可信 Scope Header 必须同时匹配，未配置 Token 时 fail-closed。
5. Runtime ACK：租户路径上的匿名 ACK 下线，Online/Flink 改为调用 `/internal/v1/releases/acks` 并携带至少 32 字节的服务断言。
6. 配置：移除代码库中的 JWT、身份交换和内部服务断言默认值；Helm Secret 分别注入三类独立 Secret，并停止通过 Gateway 暴露 Analytics。
7. Legacy Demo：无租户字段的 `/api/rules`、`/api/risks`、`/api/stats` 默认关闭，只能由显式本地兼容开关启用。

## 数据库交付

- 正向迁移：`db/migrations/V20260823_2__security_authorization_baseline.sql`
- Docker 初始化：`db/init/60-security-authorization.sql`
- 回滚脚本：`db/rollback/V20260823_2__security_authorization_baseline.sql`
- 回滚说明：`db/rollback/V20260823_2__security_authorization_baseline.md`

迁移为存量租户创建身份管理权限并绑定 Owner/Admin/System Role，同时向平台租户管理员角色增加权益治理权限。接口路径和认证方式属于有意的安全性破坏变更，数据库单独回滚不会恢复旧接口。

## 已完成验证

- Control/Online/Analytics Reactor：`63 + 12 + 6` 个专项测试通过；依赖模块测试同时通过。
- Flink 动态主链：`7` 个测试通过，Runtime ACK Sink 编译通过。
- 前端：租户端及平台端 ESLint、TypeScript 和生产构建通过。
- OpenAPI TypeScript：Control、Operations、Entitlements 重新生成通过。

## 待完成门禁

1. 在 MySQL 8 存量夹具执行正向迁移两次，验证可重入，再执行回滚和恢复。
2. 使用平台 Token、租户 Owner Token、普通成员 Token 和无 Token 覆盖成员/RBAC、平台套餐、租户配额、平台入驻的 `200/401/403/404` 矩阵。
3. 用真实 Online 与 Flink 实例验证 Runtime ACK：正确断言可推进发布，缺失/错误断言返回 `401` 且不写 ACK。
4. 用 Analytics 内部 Token 验证四级 Scope 完全匹配；任一级 Header 与路径不一致返回 `404`，Gateway 无 Analytics 外部路由。
