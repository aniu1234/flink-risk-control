# V20260818_8 rollback

本迁移只为 `onboarding_task.source_request_id` 增加唯一索引，确保一个外部请求号只产生一套租户基础资源，不修改已有业务数据。

回滚前应确认旧版本应用不会并发处理相同 `X-Request-Id`。确认后执行：

```sql
ALTER TABLE onboarding_task DROP INDEX uk_onboarding_source_request;
```

回滚索引不会删除已经创建的租户、工作空间、应用、环境或入驻任务。
