# 10. 数据需求

[返回章节目录](README.md)

## 10.1 SaaS 控制面数据

本章使用 `docs/sql/riskflow_saas_mysql8_full_schema.sql` 中的物理表名作为数据库权威口径。产品概念可以使用“订阅、账单、成员角色”等业务名称，但落库、接口和技术设计统一采用以下表名；现有 `rule_config`、`risk_result` 仅作为兼容迁移对象，不再作为新功能的目标表。

| 实体                                                       | 关键字段                                                                | 说明                               |
| ---------------------------------------------------------- | ----------------------------------------------------------------------- | ---------------------------------- |
| `tenant`                                                   | `id`、`code`、`name`、`status`、`region`、`timezone`、`isolation_level` | 租户主档                           |
| `platform_user`                                            | `platform_user_id`、登录标识、身份源、状态                              | 平台级身份账号，不直接承载租户权限 |
| `tenant_member`                                            | `tenant_id`、`platform_user_id`、状态、加入时间                         | 用户与租户的多对多关系             |
| `platform_role` / `platform_permission`                    | 权限命名空间、作用域、系统预置标记                                      | 平台侧角色和权限                   |
| `tenant_role` / `tenant_permission` / `tenant_member_role` | 成员、角色、应用和环境范围                                              | 租户内授权关系                     |
| `workspace` / `application`                                | `tenant_id`、编码、状态                                                 | 租户业务资源层级                   |
| `app_environment`                                          | 应用、环境、接入状态、资源路由                                          | DEV/TEST/PROD 隔离                 |
| `api_credential`                                           | 归属、范围、密文/哈希、过期时间、状态                                   | API、OAuth、Kafka 凭证             |
| `plan` / `plan_version`                                    | 套餐、版本、状态                                                        | 套餐版本化定义                     |
| `entitlement`                                              | 功能编码、配额项、限制方式                                              | 功能和数值权益                     |
| `tenant_subscription` / `tenant_subscription_history`      | 租户、套餐版本、周期、状态                                              | 租户订阅及变更历史                 |
| `tenant_entitlement` / `entitlement_snapshot`              | 权益项、限制方式、快照版本、有效期                                      | 租户个性化权益和运行时快照         |
| `tenant_runtime_profile`                                   | 租户作用域、配置版本、资源路由、快照、校验和、状态                      | 控制面编译给数据面的不可变运行档案 |
| `config_release`                                           | 目标作用域、旧/新版本、组件 ACK、发布状态                               | 跟踪配置生效和回滚                 |
| `resource_route`                                           | 隔离等级、Kafka/Flink/DB/Redis 路由、有效期                             | 共享或专属资源选择依据             |
| `usage_ledger`                                             | 租户、指标、时间桶、数量、来源幂等键                                    | 不可变用量账本                     |
| `idempotency_record`                                       | 租户、应用、环境、幂等键、原响应、过期时间                              | 防止开放接口重复处理               |
| `audit_log`                                                | 主体、租户、资源、动作、前后值、结果                                    | 平台和租户全量审计                 |
| `support_session`                                          | 工单、租户、授权人、范围、有效期                                        | 平台支持租户的受控会话             |
| `lead` / `trial_application`                               | 来源、联系人、状态、负责人、转化租户                                    | 官网线索和试用申请                 |
| `tenant_invitation`                                        | 租户、邀请人、接收标识、角色、到期时间、状态                            | 成员邀请及接受流程                 |
| `identity_session` / `mfa_factor` / `auth_session`         | 用户、设备、会话、认证方式、撤销状态                                    | 登录安全、令牌和全局会话管理       |
| `onboarding_progress`                                      | 租户、里程碑、完成时间、来源对象                                        | 首次激活和客户成功漏斗             |
| `contract` / `billing_account`                             | 租户、主体、周期、币种、付款条款                                        | 商务合同和账单账户                 |
| `invoice` / `invoice_item` / `billing_adjustment`          | 账期、状态、用量快照、金额、冲正                                        | 可追溯账单及修正                   |
| `event_ingest` / `decision_request`                        | 事件、请求、作用域、幂等键、接收状态                                    | 输入事实和在线/流式决策请求        |
| `decision_fact` / `decision_rule_hit`                      | 决策、风险等级、动作、规则命中、解释版本                                | 不可变决策事实和可解释明细         |
| `decision_output` / `decision_disposition`                 | 输出通道、投递状态、业务执行回传                                        | 决策分发与业务处置结果             |
| `webhook_endpoint` / `webhook_delivery`                    | 作用域、订阅事件、签名密钥、投递结果                                    | 回调配置、重试和重放               |
| `api_request_log`                                          | 请求、租户、应用、环境、接口、耗时、结果                                | 开发者调用观察与问题定位           |
| `notification` / `notification_delivery`                   | 类型、接收人、通道、去重键、投递状态                                    | 站内及多通道消息                   |
| `alert_rule` / `incident`                                  | 指标、阈值、指纹、级别、状态、影响范围                                  | 告警聚合与故障管理                 |
| `support_ticket` / `ticket_comment`                        | 租户、分类、优先级、SLA、负责人、状态                                   | 客户服务闭环                       |
| `service_announcement`                                     | 影响范围、发布时间、状态、内容版本                                      | 维护、故障和产品公告               |
| `feature_flag`                                             | 功能、目标套餐/租户/区域、有效期、状态                                  | 功能灰度和产品治理                 |
| `product_template`                                         | 类型、场景、版本、发布状态、内容引用                                    | 规则、策略和场景模板               |

## 10.2 租户业务数据约束

- `rule_config`、规则版本、策略集、风险结果、审核、Webhook、导出任务等所有租户业务表强制包含 `tenant_id`。
- 应用级数据同时包含 `workspace_id`、`app_id`、`environment`；字段非空规则由资源类型决定。
- 唯一约束采用租户作用域，例如规则名称唯一键为 `tenant_id + app_id + environment + name + version`。
- 查询索引以 `tenant_id` 为首列，再结合应用、环境、时间和业务检索字段设计。
- 分库分表路由首先使用 `tenant_id`，企业专属租户可映射到独立数据源。
- 禁止业务表以固定默认租户填充缺失上下文；历史数据迁移必须建立明确的系统租户或迁移租户映射。

## 10.3 规则数据

现有 `rule_config` 的迁移目标是 `rule_set`、`rule_definition`、`rule_version` 和 `rule_test_case` 四张表：

- 规则名称、场景、优先级和当前版本归 `rule_set` / `rule_definition` 管理。
- 表达式、输入 schema、编译产物、有效期和发布状态归 `rule_version` 管理。
- 规则回放、单元测试和预期结果归 `rule_test_case` 管理。
- 规则动作统一使用 `ALLOW`、`WARN`、`VERIFY`、`REVIEW`、`LIMIT`、`DISABLE`、`BLOCK`；禁止再新增 `CHALLENGE`、`HOLD`、`FORBID` 等同义值。
- 生产规则通过 `config_release`、`release_command`、`release_command_ack` 和 `runtime_snapshot` 留存发布与运行版本，禁止仅依赖当前行保存历史。

## 10.4 风险结果数据

现有 `risk_result` 的迁移目标是“输入请求 → 决策事实 → 输出与处置”的事实链：

- `event_ingest` 保存受信任的原始事件摘要、校验结果、去重键和载荷引用。
- `decision_request` 保存同步/流式请求及幂等状态；`decision_fact` 保存最终等级、分数、动作、原因、快照和引擎版本。
- `decision_rule_hit` 保存全部规则评估结果，`is_hit=1` 表示实际命中；不能只保存最终规则。
- `decision_output` 保存 Redis、Kafka、MySQL、Webhook 等输出通道状态；`decision_disposition` 保存业务系统回传的执行结果。
- 所有决策事实都必须带 `tenant_id + workspace_id + app_id + environment_id`，并通过 `request_id`、`event_id`、`trace_id` 串起链路。
- 动作和状态字段使用技术 schema 的枚举，产品展示可以做中文映射，但不得在不同表中定义同义枚举。

## 10.5 数据保留与租户删除

- Redis 决策缓存默认 1 小时，可按场景配置。
- MySQL 风险明细默认在线保留 180 天，之后归档；实际周期由合规和数据量评审确认。
- 审计日志默认保留 1 年。
- IP、设备、地址等敏感字段应加密存储或脱敏展示，并设置访问审计。
- 数据保留周期受套餐和合规上限共同控制，套餐升级可延长后续数据保留，但不得自动恢复已清理数据。
- 租户进入 `CLOSING` 后提供一次完整导出窗口；进入 `DELETED` 后按数据清单清理业务表、缓存、Topic、对象文件、搜索索引和备份引用。
- 删除任务生成不可篡改的执行报告，记录各存储介质的删除状态；法定必须保留的审计数据与业务数据分库存放并持续脱敏。

---
