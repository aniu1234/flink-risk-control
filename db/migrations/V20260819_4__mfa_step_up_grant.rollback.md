# V20260819_4 rollback

1. 停止签发新的 MFA step-up grant。
2. 确认所有未消费 grant 已过期，或先将其标记为 `ARCHIVED`。
3. 删除 `mfa_step_up_grant` 表。

`mfa_factor` 为既有表，本迁移不会删除或修改用户已经登记的 MFA 因子。
