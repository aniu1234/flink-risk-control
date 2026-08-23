# V20260823_4 发布可靠性回滚说明

1. 先停止 `riskflow.release.reconciler`，避免回滚期间创建新的重试或自动回滚发布单。
2. 将 Control、Online 和 Flink 同时回滚到不发送/消费 `CONFIG_ROLLBACK_REQUESTED` 的上一版本。
3. 执行同名回滚 SQL，移除 `release.rollback` 权限绑定。
4. 新增列和索引保持不删除；它们是向后兼容的扩展字段，保留可避免破坏在途发布数据。
5. 回滚前记录所有 `DEPLOYING` 发布单，人工确认运行时版本后再决定标记为 `FAILED` 或继续等待。
