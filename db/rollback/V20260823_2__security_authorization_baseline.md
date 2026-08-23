# V20260823_2 回滚说明

执行 `V20260823_2__security_authorization_baseline.sql` 前应先备份权限关系表。

回滚脚本会移除本阶段新增的租户身份管理权限、平台权益治理权限及其角色绑定。若上线后管理员已经手工复用了这些权限码，先导出 `tenant_role_permission`、`platform_role_permission` 的新增关系，再决定是否执行全量回滚。

接口兼容性：回滚数据库不会自动恢复已下线的客户端 `X-Operator-Id` 头，也不会恢复租户侧套餐写接口；应用版本必须同步回滚。
