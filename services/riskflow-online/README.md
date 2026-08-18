# riskflow-online

在线同步决策服务，已进入 B2 在线决策事实链建设。

责任边界：TenantContext、RuntimeProfile、特征读取、幂等、规则执行和 DecisionFact 发布。不得直接依赖控制面的 Mapper 或 Flink State。

当前实现：

- 两阶段 Runtime Snapshot 准备与激活。
- 基于 Redisson SDK 的租户全 Scope 决策幂等锁和结果缓存。
- 相同 `tenantId/workspaceId/appId/environment/requestId` 返回首次决策结果。
- `RiskFlowKey` 凭证经控制面内部解析接口换取可信 Scope，Body Scope 不能覆盖凭证绑定。
- 凭证 Scope 使用 Redisson 短 TTL 缓存，缓存 Key 不包含明文 Secret。

待实现：在线特征、超时降级、DecisionFact 发布和容量验收。
