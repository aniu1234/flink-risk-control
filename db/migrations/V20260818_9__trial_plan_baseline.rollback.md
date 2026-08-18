# V20260818_9 回滚说明

本迁移只写入 `trial:v1` 套餐基线，不修改表结构。

若没有租户订阅引用该套餐，可执行：

```sql
DELETE FROM plan
WHERE plan_id = 'pln_0000000000000000000001'
  AND plan_code = 'trial'
  AND plan_version = 'v1';
```

若 `tenant_subscription` 已引用该套餐，不得直接删除。应先停止 `B5-02` 完成接口，将套餐标记为
`DEPRECATED`，保留已有订阅和权益快照；存量试用租户继续按快照运行。
