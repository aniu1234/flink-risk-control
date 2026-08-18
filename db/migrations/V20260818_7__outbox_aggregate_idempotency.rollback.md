# V20260818_7 rollback

该迁移将 Outbox 幂等约束从 Kafka `event_key` 调整为聚合事件身份
`(tenant_id, aggregate_type, aggregate_id, event_type)`，使同一主体可以持续使用稳定 Kafka 分区键。

迁移还会把旧 `payload_json/available_at/published_at/retry_count` 收口到
`event_payload_json/next_send_at/send_count`。新模型与旧业务数据兼容，建议应用回滚时保留。

必须恢复旧字段和约束时，先确认同一 `tenant_id + topic_hint + event_key` 没有多行，再执行：

```sql
ALTER TABLE outbox_event DROP INDEX uk_outbox_aggregate_event;
ALTER TABLE outbox_event
  ADD COLUMN payload_json JSON NULL,
  ADD COLUMN available_at DATETIME(6) NULL,
  ADD COLUMN published_at DATETIME(6) NULL,
  ADD COLUMN retry_count INT UNSIGNED NOT NULL DEFAULT 0;
UPDATE outbox_event
   SET payload_json = event_payload_json,
       available_at = next_send_at,
       retry_count = send_count;
ALTER TABLE outbox_event
  ADD UNIQUE KEY uk_outbox_key (tenant_id, topic_hint, event_key);
```

若检查发现重复分区键，不得强行恢复旧索引，否则会阻断迁移。
