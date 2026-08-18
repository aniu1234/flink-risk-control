# V20260818_2 rollback notes

`runtime_snapshot.workspace_id` 和作用域索引属于兼容性扩展。默认只回滚应用，不删除列和索引，旧应用会忽略它们。

确认所有新应用已停止写入并完成备份后，可选执行：

```sql
DROP INDEX idx_runtime_snapshot_scope_version ON runtime_snapshot;
ALTER TABLE runtime_snapshot DROP COLUMN workspace_id;
```

若 `workspace_id` 已用于区分同租户不同工作空间的快照，禁止执行 DDL 收缩，否则会失去隔离维度。

