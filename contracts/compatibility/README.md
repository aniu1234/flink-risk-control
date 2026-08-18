# Contract Compatibility Policy

1. 新增字段默认必须是可选字段，旧消费者不能因为未知字段失败。
2. 不删除、不重命名、不改变字段类型；破坏性变更使用新的 schema/topic 主版本。
3. Topic 使用 `risk.<domain>.<action>.v<major>`；minor 兼容变更更新 Schema Registry 版本，不覆盖历史语义。
4. OpenAPI、AsyncAPI 和 JSON Schema 必须在同一提交中更新，并记录兼容性结论。
5. 事实事件必须保留 `eventId`、`decisionId`、租户范围和运行时版本，便于重放与对账。
