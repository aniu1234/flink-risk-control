# V20260822_2 回滚说明

## 影响

- `runtime_snapshot.workspace_id` 从可空收紧为必填，并通过 `config_release.release_id` 回填。
- 规则集、规则定义、运行时快照和运行时画像的唯一键统一扩展为四级作用域：
  `tenantId + workspaceId + appId + environmentId`。

## 上线前检查

执行迁移前必须确认所有历史 `runtime_snapshot.release_id` 都能关联到 `config_release`。如果存在孤儿快照，先补齐归属；迁移会在把 `workspace_id` 改为 `NOT NULL` 时主动失败，避免产生无归属快照。

## 回滚

执行 `db/rollback/V20260822_2__four_level_runtime_scope.sql`。回滚会恢复旧唯一键并把
`runtime_snapshot.workspace_id` 改回可空；若不同工作空间下已出现旧唯一键定义认为重复的数据，回滚会失败，必须先合并或归档冲突数据。
