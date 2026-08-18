# RiskFlow 控制台开发计划

## 产品边界

前端采用同一代码库内的双工作台路由：租户工作台使用 `/console`，平台运营端使用 `/platform`。当前阶段先完成租户工作台，平台端保留架构边界。

所有业务请求由统一 Scope Provider 注入 `tenantId/workspaceId/appId/environmentId`。页面不得自行缓存或拼接另一套作用域；切换作用域时应清理查询缓存、未提交表单和订阅连接。

## 技术方案

- React 18、TypeScript strict、Vite 8、Ant Design 5 与 Pro Components。
- Axios 负责契约传输；TanStack Query 5 已接入正式控制台，统一四级 Scope 缓存键、请求取消、失效刷新和发布状态轮询。
- `B6-01` 已通过生产构建与 ESLint 验收，详见 [前端数据访问基线验收](verification/B6-01-frontend-query-baseline.md)。
- `B6-02` 正在将手写 DTO 收口为 OpenAPI 3.1 生成类型；生成链路已接入，构建、Lint 与契约漂移门禁待验收。
- 正式控制台已完成路由级动态加载与 Rolldown Vendor 分组，入口 JS 降至 `10.21kB`，最大 chunk 为 `161.72kB`。
- Control API 已接入 `openapi-typescript 7.13.0`，从 OpenAPI 3.1 自动生成 `paths/components/operations`；策略、规则、版本、诊断、发布和 ACK 响应 DTO 已切换为生成类型，身份与请求 Payload 类型后续继续收口。
- 服务端权限是最终授权依据；菜单权限只控制体验。
- 服务端存储 UTC，界面按租户时区格式化。

## 页面分期

| 阶段 | 页面 | 交付能力 |
|---|---|---|
| F1 当前 | 控制台骨架、作用域切换、运行概览、策略集、发布中心 | 真实列表 API、创建策略集、创建/校验/部署发布单 |
| F2 | 规则编辑器、版本差异、测试样本、审批抽屉 | Monaco 编辑、表达式诊断、测试证据、审批流 |
| F3 | 风险运营、决策详情、案件与告警 | 可解释证据链、动作回传、重试与补偿 |
| F4 | 成员、角色、凭证、审计 | RBAC、Secret 一次展示、操作审计 |
| F5 | 平台运营端 | 租户 360、套餐配额、SLA、支持会话 |

## 近期顺序

1. 从 OpenAPI 生成控制面客户端并引入 TanStack Query Provider。
2. 补齐规则和规则版本列表 API，完成策略详情与 Aviator 编辑器。
3. 增加发布详情、运行时 ACK 实例列表、失败原因和重试入口。
4. 接入真实登录会话与服务端权限菜单，移除本地 token 过渡逻辑。
5. 建立桌面端与移动端关键路径测试。
