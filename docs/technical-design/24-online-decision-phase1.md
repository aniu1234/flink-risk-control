# 24. 在线决策 Phase 1

## Implemented

- 新增独立 `riskflow-online` 服务，不读取控制面数据库。
- 使用本地不可变 `RuntimeSnapshot`，规则安装后通过原子引用切换。
- 使用 `riskflow-decision-kernel` 编译并执行规则。
- 同步请求先完成租户作用域、运行时版本和特征上下文校验。
- 无匹配规则返回普通 `LOW + ALLOW`；依赖失败则按版本化环境策略返回明确的降级结果。
- 已接入 Redisson 热特征、新鲜度检查、总 deadline 和 `FAIL_OPEN/FAIL_CLOSED/STATIC_ACTION`。
- 已接入 Kafka 命令消费、快照 checksum 校验、原子安装和控制面 ACK 回写；生产环境需将 ACK HTTP Adapter 接入网关鉴权和真实 workspace 路由。

## In progress

- ACK HTTP Adapter 接入生产网关鉴权、真实 workspace 路由和可观测重试。

## Planned

- 接入外部模型 Adapter，并完成快照回滚和性能验收。
- Dubbo 不进入本阶段；跨进程同步调用仍按 gRPC/Protobuf 基线评估。
