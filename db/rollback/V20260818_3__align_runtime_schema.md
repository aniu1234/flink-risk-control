# V20260818_3 rollback notes

该迁移保留历史列，只新增当前运行时列并回填，因此正常回滚只需要回滚应用版本，不需要立即删除数据列。

确认旧应用已恢复且新列不再写入后，可在维护窗口删除：`rule_set_id`、`source_runtime_snapshot_id`、`target_runtime_snapshot_id`、`expected_impact_tenant_app_envs`、`release_note`、`runtime_snapshot.workspace_id`、`outbox_event.payload_json`、`available_at`、`published_at`、`retry_count`。

`outbox_event.status` 回滚前必须先把 `PENDING/RETRYING/FAILED` 映射回旧枚举值；禁止直接收窄 ENUM 导致存量状态丢失。
