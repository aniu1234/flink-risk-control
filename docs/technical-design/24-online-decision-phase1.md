# 24. 在线决策 Phase 1

- 新增独立 `riskflow-online` 服务，不读取控制面数据库。
- 使用本地不可变 `RuntimeSnapshot`，规则安装后通过原子引用切换。
- 使用 `riskflow-decision-kernel` 编译并执行规则。
- 同步请求先完成租户作用域、运行时版本和特征上下文校验。
- 无匹配规则默认返回 `LOW + ALLOW`，后续按租户降级策略配置化。
- 当前快照安装入口仍是内部组件边界，下一步接入配置分发服务的 `PREPARE/ACTIVATE` 消费和快照 checksum 校验。
- 已接入 Kafka 命令消费、快照 checksum 校验、原子安装和控制面 ACK 回写；生产环境需将 ACK HTTP Adapter 接入网关鉴权和真实 workspace 路由。
- Dubbo 不进入本阶段；跨进程同步调用仍按 gRPC/Protobuf 基线评估。
