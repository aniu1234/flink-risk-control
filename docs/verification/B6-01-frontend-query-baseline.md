# B6-01 前端数据访问基线验收

- 任务 ID：`B6-01`
- 状态：`DONE`
- 验收日期：`2026-08-18`
- 技术基线：React 18、TypeScript 5.5、Vite 8、TanStack Query 5.101.4、Axios 1.7

## 实施范围

- 在应用根节点接入单例 `QueryClientProvider`。
- Query Key 强制包含 `tenantId/workspaceId/appId/environmentId` 四级 Scope。
- 登录、退出、会话过期和 Scope 切换时取消请求并清空服务端状态缓存。
- 策略集、规则、规则版本、表达式诊断、发布单和 Runtime ACK 迁移到 `useQuery/useMutation`。
- Axios 查询接口支持 `AbortSignal`，Scope 切换可取消在途请求。
- Mutation 成功后按当前 Scope 和资源边界精确失效缓存。
- 发布单仅在 `DEPLOYING` 状态执行三秒轮询，Overview 与发布中心共享缓存。
- 正式控制台补齐 Overview 路由，移除旧 Demo Router、旧 `/api` Axios Client、`useRequest` 和重复 service。

## 验收结果

| 门禁                  | 命令            | 结果         |
| --------------------- | --------------- | ------------ |
| TypeScript 与生产构建 | `npm run build` | PASS         |
| ESLint                | `npm run lint`  | PASS，零错误 |

构建产物：

- Client CSS：`34.92kB`，gzip `8.11kB`。
- Client JS：`1,242.59kB`，gzip `389.11kB`。
- Vite 构建完成，3097 个模块转换成功。

## 验收期间修正

首次 lint 运行发现仓库没有 ESLint 配置。已新增 `.eslintrc.cjs`，使用项目已有的 ESLint 8、TypeScript parser 和 React 插件，并与当前 `tsconfig` 的 unused 策略保持一致。补齐后 lint 通过。

## 后续事项

- 路由与 Vendor 拆包已于后续优化中完成：入口 JS 从 `1,242.59kB` 降至 `10.21kB`，最大 chunk 为 `161.72kB`，构建不再出现 500kB 大包警告。
- npm 审计报告现有依赖树包含 17 个漏洞，其中 14 个为 high；本任务未执行可能引入破坏性升级的 `npm audit fix --force`，需要独立安全升级任务处理。
- `B6-02` 已完成 Control 与 Risk Operations 的 OpenAPI 3.1 类型生成和契约漂移门禁；策略、规则、版本、诊断、发布与 ACK 主链 DTO 已使用生成类型。

## 路由与 Vendor 拆包复验

- React `lazy()`：Landing、Login、Overview、Strategies、Strategy Detail、Releases 均按路由动态加载。
- Rolldown 分组：`react-runtime`、`query-http`、`antd-ui`、`vendor`，单组目标上限约 350kB。
- 生产构建：PASS，3098 个模块转换成功。
- ESLint：PASS，零错误。

| 产物                  |     拆分前 |   拆分后 |    Gzip |
| --------------------- | ---------: | -------: | ------: |
| 入口 JS               | 1,242.59kB |  10.21kB |  4.25kB |
| React Runtime         | 包含于入口 | 161.72kB | 53.18kB |
| Query + Axios         | 包含于入口 |  79.95kB | 27.08kB |
| 最大 Ant Design chunk | 包含于入口 | 131.46kB | 35.17kB |
| 最大业务页面 Landing  | 包含于入口 |  21.82kB |  6.30kB |
