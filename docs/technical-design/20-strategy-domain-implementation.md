# 20. 策略域第一阶段实现

本阶段将旧 `rule_config` 兼容接口与正式策略域分离，正式链路使用：

`rule_set -> rule_definition -> rule_version -> validate -> config_release`

当前已实现：

- 租户、工作空间、应用、环境作用域校验。
- 规则集创建与状态初始化。
- 规则定义创建，规则元数据与 DSL 版本分离。
- 规则版本递增和不可变 DSL 保存。
- 使用 `riskflow-decision-kernel` 的 Aviator 编译器执行显式版本校验。
- 生成 SHA-256 编译校验摘要，只有校验通过版本才进入 `APPROVED`。
- 所有策略管理接口接入 `@RequirePermission`。

策略版本已接入 `config_release`、`runtime_snapshot`、Outbox 和运行时 ACK 发布链。当前仍需补齐持久化测试用例、审批策略、发布超时和回滚。
