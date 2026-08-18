# riskflow-online

在线同步决策服务，当前为 Phase 3 预留目录。

责任边界：TenantContext、RuntimeProfile、特征读取、幂等、规则执行和 DecisionFact 发布。不得直接依赖控制面的 Mapper 或 Flink State。
