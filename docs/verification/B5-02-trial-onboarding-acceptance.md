# B5-02 试用入驻完成闭环验收

- 任务 ID：`B5-02`
- 验收日期：2026-08-19
- 状态：`DONE`

## 首轮结果

- Maven Reactor 42/42 通过；前端 OpenAPI 类型生成、生产构建和 ESLint 通过。
- MySQL 8.4.10 完整初始化 90 张表，`trial:v1` 套餐正确安装。
- 基础入驻 `201`、完成 `200`、两类重放 `409`。
- 成功租户的管理员、角色绑定、订阅、权益快照、凭证和审计均恰好一条。
- 伪造 `appId` 返回 `400`，租户保持 `PENDING`，成员、订阅和凭证副作用均为零。
- 首轮发现未知 `credentialScopes` 可被签发，验收阻断。

## 修复门禁

1. 未知 Scope 必须在写入管理员、订阅和凭证前返回 `400 INVALID_REQUEST`。
2. 凭证领域单测必须覆盖合法、重复、空值和未知 Scope。
3. 正常入驻仍必须返回一次性 Secret，重放不得再次展示。
4. 控制面测试、OpenAPI 类型生成、前端构建和 ESLint 必须全部通过。

兼容性基线采用在线服务实际执行的 `decision.evaluate`、`event.ingest`、`event.replay`；
不引入没有运行时消费者支持的别名。

## 最终复验

- Maven Reactor 31/31 通过；前端 OpenAPI 类型生成、生产构建和 ESLint 通过。
- 合法默认 Scope 为 `decision.evaluate + event.ingest`，租户进入 `TRIAL`，任务进入 `DONE/TRIAL_READY/100%`。
- 未知 `invalid:scope` 返回 `400 INVALID_REQUEST`。
- 失败租户保持 `PENDING/IN_PROGRESS/BASE_SCOPE_READY/40%`。
- 成员、角色、角色绑定、订阅、权益快照、凭证和审计七类副作用计数均为 0，事务回滚通过。
- 运行日志已从版本库删除，`logs/` 和 `*.log.gz` 已加入忽略规则。
