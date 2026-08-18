# V20260818 rollback notes

该版本采用 expand-only 迁移。默认回滚方案是先回滚应用版本，保留 `runtime_snapshot_content`、`release_runtime_ack` 和 `config_release.rule_set_id`，不执行即时 DDL 收缩。

## 默认无损回滚

1. 停止新版本 Control、Online 和 Runtime 消费者写入。
2. 确认 Outbox 没有处理中事件，并记录迁移前后行数。
3. 回滚应用镜像；旧应用继续使用历史列，不受新增对象影响。
4. 保留新增表和列至少一个完整发布与回滚观察周期。

## 可选 DDL 收缩

只有确认新增对象没有业务数据、没有运行实例引用，且已完成备份后，才可在维护窗口删除：

```sql
ALTER TABLE config_release DROP COLUMN rule_set_id;
DROP TABLE release_runtime_ack;
DROP TABLE runtime_snapshot_content;
```

`outbox_event` 在历史 Schema 中已经存在，本迁移不得通过回滚删除该表。

