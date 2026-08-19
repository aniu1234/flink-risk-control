# B6-03 控制台能力面验收

- 任务 ID：`B6-03`
- 状态：`DONE`
- 验收日期：`2026-08-19`
- 范围：控制台导航、九个业务模块页面、凭证与生产入驻接口、状态边界

## 实施范围

- 服务端菜单新增控制台总览、租户应用、成员权限、凭证、风险运营、数据分析、用量账单、开发者中心、通知工单和平台运营入口。
- 菜单按业务域分组，并支持 `Ctrl/Command + K` 搜索当前成员可访问模块。
- 总览根据有效权限加载策略集和发布数据，不调用成员无权访问的查询接口。
- 租户与应用页面复用 `/api/v1/me/scopes`，不自行构造跨租户资源树。
- 成员与 RBAC 页面复用 `/api/v1/me/access`，展示 DENY 优先的有效权限快照。
- 凭证页面接入列表、创建、轮换和吊销，并把 Secret 限制在创建/轮换的一次性弹窗。
- 平台运营页面接入当前租户生产入驻任务、进度和审批；未实现跨租户平台查询。
- 风险运营、数据分析、用量账单和通知工单在查询契约未接入前明确显示 `planned / in progress`，不使用伪实时指标。
- 所有新增路由按页面动态加载；移动端使用抽屉导航和精简搜索入口。

## 权限边界

1. 服务端菜单只负责能力发现，不能替代接口鉴权。
2. 凭证操作分别校验 `credential.read/write/rotate/revoke`。
3. 生产入驻查询、发起和审批分别校验 `tenant.read`、`release.deploy`、`tenant.write`。
4. Scope 切换后取消在途请求并清空 TanStack Query 缓存。
5. 无权限页面展示权限说明，不通过前端隐藏参数绕过服务端。

## 状态边界

| 能力 | 状态 | 验收口径 |
|---|---|---|
| 租户 Scope 拓扑 | implemented | 使用当前成员真实 Scope 树 |
| 当前成员有效权限 | implemented | 展示 ALLOW/DENY 快照 |
| 凭证生命周期 | implemented | Secret 只显示一次，列表不含敏感材料 |
| 生产入驻 | implemented（当前租户） | 可查询、提交、通过、退回和查看步骤 |
| 风险运营后端 | implemented | 见 `P0-OPS-A` |
| 风险运营前端 | in progress | `P0-OPS-B` 尚未消费生成 API 类型 |
| 分析、账单、通知工单 | planned | 尚无安全租户级查询接口 |
| 跨租户平台控制台 | planned | 当前页面不能越过会话租户 |

## 验收结果

| 门禁 | 命令 | 结果 |
|---|---|---|
| Control 与 Risk Operations 类型漂移 | `npm run check:api` | PASS |
| ESLint | `npm run lint` | PASS，零错误 |
| TypeScript 与生产构建 | `npm run build` | PASS |
| 菜单 DENY 优先回归 | `PermissionAuthorizerTest` | PASS |
| 补丁格式 | `git diff --check` | PASS |

## 已知边界

- Risk Operations OpenAPI 使用包含 `/api/v1` 的完整路径；`P0-OPS-B` 接入时应使用独立客户端或规范化 Base URL，禁止重复拼接 `/api/v1/api/v1`。
- 成员/角色目录、分析、计量、通知与工单在后端只读契约完成前保持产品预览状态。
- Sites 发布配置指向的项目当前不可访问，不影响本地生产构建验收，但尚无可交付的托管 URL。

