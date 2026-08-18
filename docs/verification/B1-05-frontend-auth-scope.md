# B1-05 前端身份与 Scope 验收

验收日期：2026-08-18

## 验收范围

- 受信身份断言换取 RiskFlow 短期会话。
- Access Token 自动附加与 Refresh Token 单飞轮换。
- 当前会话退出与本地身份状态清理。
- Scope 切换时换发新会话并异步撤销旧会话。
- 服务端权限菜单驱动控制台导航和路由。
- Scope 切换后清理旧命名空间缓存，并拒绝旧 Scope 的迟到响应。
- 未认证控制台路由保护。
- 桌面端与移动端响应式页面。

## 生产构建

```text
npm run build
TypeScript: passed
Vite server build: passed
Vite client build: passed
```

客户端产物约 `1.2 MB`，Vite 给出大于 `500 kB` 的非阻塞提示。后续可按控制台路由使用动态导入拆包。

## 浏览器验收

桌面视口：`1440 x 900`

- 登录页正常渲染，无运行时错误。
- 表单标签与输入控件具备可访问名称。
- 未登录访问 `/console` 自动跳转至 `/login?redirect=%2Fconsole`。
- 登录按钮在会话初始化完成后可操作。

移动视口：`390 x 844`

```text
bodyScrollWidth: 383
innerWidth: 390
hasHorizontalOverflow: false
formWidth: 339
```

- 品牌区域与登录表单切换为纵向布局。
- 表单从双列切换为单列。
- 页面不存在横向溢出。

## 非阻塞事项

- React Router 6 提示未来 v7 的 `startTransition` 和 splat 相对路径行为将变化。
- 客户端首包需在后续性能任务中按路由拆分。
- 完整 IdP 身份交换和多 Scope 切换端到端验收需要部署环境提供有效成员、身份断言和权限数据。

## 结论

B1-05 构建及桌面、移动界面验收通过。前端身份、会话、Scope、权限菜单与缓存隔离链路已形成可交付基线。
