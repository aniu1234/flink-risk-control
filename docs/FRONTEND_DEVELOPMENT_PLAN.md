# RiskFlow 控制台开发计划

## 产品边界

目标形态采用同一代码库内的双工作台路由：租户工作台使用 `/console`，跨租户平台运营端使用 `/platform`。当前已实现的生产入驻页仍位于 `/console/platform-operations`，只处理会话绑定的当前租户；独立 `/platform` 身份域和跨租户总览为 planned，不能把当前页面描述为跨租户平台后台。

所有业务请求由统一 Scope Provider 注入 `tenantId/workspaceId/appId/environmentId`。页面不得自行缓存或拼接另一套作用域；切换作用域时应清理查询缓存、未提交表单和订阅连接。

## 技术方案

- React 18、TypeScript strict、Vite 8、Ant Design 5 与 Pro Components。
- Axios 负责契约传输；TanStack Query 5 已接入正式控制台，统一四级 Scope 缓存键、请求取消、失效刷新和发布状态轮询。
- `B6-01` 已通过生产构建与 ESLint 验收，详见 [前端数据访问基线验收](verification/B6-01-frontend-query-baseline.md)。
- `B6-02` 已完成 OpenAPI 3.1 类型生成与契约漂移门禁；`npm run check:api` 同时覆盖 Control 与 Risk Operations 生成类型。
- 正式控制台已完成路由级动态加载与 Rolldown Vendor 分组，React Runtime 与 Ant Design 分组按需加载，生产构建无 500kB 大包告警。
- Control API 与 Risk Operations API 已接入 `openapi-typescript 7.13.0`；新增页面优先复用生成 `paths/components/operations`，禁止重新手写同名响应 DTO。
- 侧栏使用 `/me/access` 返回的服务端菜单，按控制台、组织与安全、风险工作台、服务与增长、平台治理分组；支持 `Ctrl/Command + K` 搜索当前成员可访问模块。
- 服务端权限是最终授权依据；菜单权限只控制体验。
- 服务端存储 UTC，界面按租户时区格式化。

## 页面分期

| 阶段 | 页面        | 交付能力                                                 |
| ---- | ----------- | -------------------------------------------------------- | -------------------------------------------------------------------------------- |
| F1   | DONE        | 控制台骨架、作用域切换、总览、策略集、规则版本、发布中心 | 真实列表 API、表达式诊断、创建/校验/部署发布单、Runtime ACK                      |
| F2   | DONE        | 服务端菜单、真实会话、全局模块搜索、OpenAPI 类型生成     | DENY 优先权限菜单、缓存清理、契约漂移门禁                                        |
| F3   | PARTIAL     | 租户应用、当前成员权限、凭证、开发者中心                 | Scope 拓扑和凭证生命周期 implemented；成员目录/角色编排 planned                  |
| F4   | IN PROGRESS | 风险运营、决策详情、案件处置                             | `P0-OPS-A` 后端 implemented；`P0-OPS-B` 控制台接入待完成                         |
| F5   | PLANNED     | 分析、用量账单、通知工单                                 | 当前只有明确标记的产品界面，不展示伪实时数据                                     |
| F6   | PARTIAL     | 平台运营端                                               | 当前租户生产入驻 implemented；独立 `/platform`、租户 360、SLA 和支持会话 planned |

## 近期顺序

1. 完成 `P0-OPS-B`：接入 Risk Operations 生成类型，交付决策列表/详情、案件列表/详情和状态迁移。
2. 补齐成员、角色和审计的租户级查询契约，再实现目录与授权编排 UI。
3. 为分析、计量账单、通知工单补齐安全的租户级只读接口后，替换产品预览页。
4. 建立独立 `/platform` 身份域和跨租户授权模型，再迁移平台运营能力。
5. 增加桌面端、移动端、Scope 切换、401 刷新、403 权限和一次性 Secret 的关键路径自动化测试。
