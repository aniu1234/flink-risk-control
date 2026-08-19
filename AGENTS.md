# RiskFlow Agent Engineering Constraints

本文件适用于仓库内所有 Agent、自动化脚本和协作者。实现任务必须先遵守本文件，再遵守对应目录下更具体的约束。

## 1. 技术基线

- 当前可运行基线：Java 17、Spring Boot 3.2、Flink 2.2.1、Kafka KRaft、Redis、MySQL 8。
- 目标演进基线：控制面 Java 25 + Spring Boot 4.1；Flink 数据面 Java 17 + Flink 2.3；升级必须先完成 PoC、兼容性矩阵和回滚方案。
- 控制面、在线决策和 Flink 数据面必须独立部署；控制面不得被 Flink Job 反向依赖。
- 跨进程接口使用 OpenAPI 3.1、AsyncAPI 3.0、JSON Schema 或 Protobuf/gRPC；禁止新增无版本 JSON 字符串协议。
- 规则执行核心必须保持无状态；MySQL、Redis、Kafka、HTTP 调用只能通过 Adapter 接入。
- 所有中间件必须使用官方或主流 SDK：Redis 使用 Redisson，Kafka 使用 Kafka/Flink Kafka SDK，MySQL 使用 Connector/J，工作流使用 Temporal Java SDK，观测使用 OpenTelemetry SDK；业务域禁止直接 new 客户端。
- 所有请求、事件和事实必须带 `tenantId`、`workspaceId`、`appId`、`environment` 及 `eventId` 或 `decisionId`。

## 2. 代码规范

- Java 包名按模块边界使用 `com.qinyadan.risk.<module>`，禁止跨模块引用对方的 `infrastructure`、Mapper、Entity。
- 控制面按 `api/application/domain/infrastructure` 分层；Flink 按 `job/source/routing/process/cep/state/timer/sink` 分层。
- DTO、Entity、Domain Object、Persistence Model 不混用；跨模块对象必须进入 `contracts`。
- 方法和类保持单一职责；禁止静态全局可变状态、裸线程、吞异常和无上限重试。
- 所有外部副作用必须具备超时、重试边界、幂等键和可观测日志。
- 日志不得输出 Token、密钥、完整手机号、身份证号或原始敏感 payload；日志必须包含 `traceId`、`tenantId` 和业务主键。
- 新代码默认 Java 17 语法；不得为了兼容旧 Demo 继续新增 Java 8 写法。
- SQL 必须参数化，查询必须显式租户过滤；Redis Key、Kafka Topic、Flink Key 必须经过统一构造器。
- SDK 配置、连接池、超时、重试、序列化和关闭生命周期统一放在 `platform` 或对应基础设施 Adapter。

## 3. 测试与交付门禁

- 新增领域逻辑必须有单元测试；接口必须有契约测试；消息消费者必须覆盖重复、乱序、重试和 DLQ。
- 涉及租户、发布、回滚、计量、通知或数据迁移的改动必须增加隔离和幂等测试。
- 修改数据库必须同时提供正向迁移、回滚说明和数据兼容策略。
- 修改事件 Schema 必须说明兼容性，并同步更新 AsyncAPI/JSON Schema/Protobuf。
- 提交前由开发者执行与改动相关的格式化、静态检查、单测和模块构建；Agent 未被明确要求时不扩大验证范围。

## 4. Git 提交规范

提交信息采用 Conventional Commits：

```text
<type>(<scope>): <简短动作>
```

允许的 `type`：`feat`、`fix`、`refactor`、`docs`、`test`、`build`、`ci`、`perf`、`chore`。

- 一个提交只解决一个逻辑问题，目录迁移、功能实现、格式化不得混成无关提交。
- `scope` 使用模块名，例如 `contracts`、`decision-kernel`、`flink-job`、`control`、`docs`。
- 提交正文说明背景、方案、兼容性、数据库或配置影响；破坏性变更必须写 `BREAKING CHANGE:`。
- 不提交密钥、个人配置、IDE 临时文件、构建产物和 `node_modules`。
- 分支默认使用 `codex/<type>-<scope>`；禁止直接改写历史提交或强制推送。

推荐提交序列：

1. `chore(repo): establish agent constraints`
2. `refactor(structure): split contracts and runtime modules`
3. `feat(decision-kernel): add versioned rule execution core`
4. `feat(control): implement tenant and strategy workflows`
5. `feat(streaming): implement tenant-scoped event pipeline`

## 5. Agent 工作边界

- 修改前先定位模块责任和依赖方向；不通过复制代码绕过边界。
- 不执行 `git reset --hard`、`git checkout --`、批量删除或覆盖用户变更。
- 不把目标架构中的未实现能力伪装成已完成；文档必须区分 `implemented`、`in progress` 和 `planned`。
- 每次结构迁移都要同步更新 Maven 聚合、启动命令、部署挂载、文档索引和开发计划。

## 6. 代码格式化

- 修改代码后执行 `./scripts/format.sh`，统一格式化 Java、Go、TypeScript、JSON、YAML 和 Markdown。
- 提交前执行 `./scripts/format-check.sh`，只检查格式且不改写文件。
- Java 使用 Spotless 和 google-java-format，Go 使用 gofmt，前端、契约、Node.js SDK 和文档使用 Prettier。
- 功能提交不得夹带与本次改动无关的全仓库格式化结果；历史代码格式化应使用独立提交。
