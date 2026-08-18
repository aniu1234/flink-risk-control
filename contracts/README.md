# RiskFlow Contracts

本模块只保存跨进程、跨运行时共享的契约，不放数据库 Entity、Mapper、Spring Bean 或外部客户端。

当前契约：

- `EventEnvelope`：事件接入、Flink、回放共用的事件信封。
- `DecisionRequest`：在线同步决策请求。
- `DecisionFact`：在线和流式决策统一输出的追加事实。
- `RuntimeProfile`：不可变规则运行时快照。
- `ErrorCode`：稳定错误码。
- `openapi/riskflow-control.yaml`：同步决策、策略和发布 HTTP 契约。
- `asyncapi/riskflow-events.yaml`：事件接入、DecisionFact、消费者与 DLQ 契约。
- `json-schema/`：跨语言消息 payload Schema。

后续契约继续统一放在本目录下并按主版本维护。前端 OpenAPI Client 生成仍处于 planned，生成前不得继续扩展手写重复 DTO。
