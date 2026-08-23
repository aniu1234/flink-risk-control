# 31. 智能风控增强平台技术架构

## 31.1 目标与非目标

本方案映射产品需求 `FR-21` 至 `FR-28`，定义策略实验、效果分析、特征、图谱、名单、模型、行业模板和专属资源交付的目标架构。

目标：

- 保持在线决策无状态、低延迟和可降级。
- 使用不可变版本统一规则、特征、名单、模型和模板。
- 让历史回放、影子评估和生产结果使用同一决策语义。
- 将企业专属资源差异收敛到 ResourceRoute 和 Adapter。

非目标：

- 首期不建设通用 AutoML、Notebook 和大规模训练调度平台。
- 不把图查询、离线存储或模型训练放入同步决策主链。
- 不允许实验任务调用生产 Webhook、账单、名单写入和业务回调。

当前状态为 `planned`。现有服务仅提供部分基础数据和运行能力。

## 31.2 总体架构

```mermaid
flowchart LR
    UI[策略/特征/图谱/模型控制台] --> CONTROL[RiskFlow Control]
    CONTROL --> META[(MySQL Metadata)]
    CONTROL --> TEMPORAL[Temporal Workflow]
    CONTROL --> SNAPSHOT[Immutable Runtime Snapshot]

    EVENT[Kafka EventEnvelope] --> ONLINE[Online Decision]
    EVENT --> FLINK[Flink Streaming]
    ONLINE --> FACT[DecisionFact]
    FLINK --> FACT
    FACT --> KAFKA[(Kafka Fact Topic)]
    KAFKA --> CH[(ClickHouse Projection)]
    KAFKA --> LAKE[(S3/Paimon History)]
    KAFKA --> GRAPH[Graph Projection]

    LAB[Experiment Worker] --> LAKE
    LAB --> SNAPSHOT
    LAB --> EVAL[(Evaluation Fact)]
    EVAL --> CH

    FEATURE[Feature Platform Adapter] --> REDIS[(Redis Online Store)]
    FEATURE --> LAKE
    REDIS --> ONLINE

    MODEL[Model Serving Adapter] --> ONLINE
    LIST[List Snapshot Adapter] --> ONLINE
    ROUTE[ResourceRoute] --> KAFKA
    ROUTE --> REDIS
    ROUTE --> META
    ROUTE --> FLINK
```

## 31.3 模块边界

| 模块                             | 责任                                              | 禁止事项                           |
| -------------------------------- | ------------------------------------------------- | ---------------------------------- |
| `riskflow-control`               | 实验、特征、名单、模型、模板和资源路由元数据/审批 | 不执行大批量回放和图查询           |
| `riskflow-online`                | 低延迟规则、名单和模型推理编排                    | 不读取离线湖、不调用图数据库遍历   |
| `riskflow-flink-job`             | 流式特征、CEP、影子分支和事实输出                 | 不反向依赖控制面实现               |
| `riskflow-analytics`             | ClickHouse 投影、效果查询和指标聚合               | 不作为决策事实源                   |
| `riskflow-experiment-worker`     | `planned`：历史回放、仿真、版本对比               | 不产生生产副作用                   |
| `riskflow-feature-worker`        | `planned`：特征计算、质量和在线/离线一致性        | 不暴露中间件客户端给业务域         |
| `riskflow-graph-projector`       | `planned`：事实到图实体/关系投影                  | 不进入同步 Decision deadline       |
| `riskflow-model-adapter`         | `planned`：模型注册、推理和漂移指标 Adapter       | 不定义业务动作字典                 |
| `riskflow-resource-orchestrator` | `planned`：专属资源申请、迁移和回滚 Saga          | 不在领域服务直接调用 K8s/Kafka SDK |

新增跨模块对象必须进入 `contracts`，业务模块不得引用其他模块的 Entity、Mapper 或 Infrastructure。

## 31.4 版本化运行快照

生产运行时不分别查询规则表、名单表和模型表，而是安装一个不可变 `RuntimeProfileSnapshot`：

```text
runtimeProfileVersion
  ├── ruleSetVersions[]
  ├── featureContractVersion
  ├── listSnapshotVersions[]
  ├── modelDeploymentVersions[]
  ├── actionMappingVersion
  ├── degradationPolicyVersion
  └── checksum
```

所有子版本必须在 PREPARE 阶段完成下载、校验和预热，ACTIVATE 后原子切换。任何子资源校验失败都不得激活部分快照。

## 31.5 策略实验与历史回放

### 31.5.1 数据集快照

回放数据集由以下版本共同定义：

- Scope、事件类型和事件时间范围。
- 原始事件快照引用与脱敏策略版本。
- 特征快照版本和缺失值策略。
- 标签截止时间与标签口径版本。
- 抽样方式、排除条件和 checksum。

历史数据优先保存在对象存储/Paimon，ClickHouse 用于筛选和聚合，不作为长期可复现样本的唯一来源。

### 31.5.2 执行模型

- 小样本仿真在受限 Worker 内执行，设置 CPU、内存、表达式步骤和 deadline 上限。
- 大规模回放使用 Flink bounded source 或独立批处理 Job，复用 Decision Kernel。
- 每次执行生成 `experiment_run` 和追加写 `evaluation_fact`。
- SideEffectPort 在实验运行时绑定 `NoopSideEffectAdapter`，从类型边界禁止 Webhook、用量和业务回调。

### 31.5.3 Champion/Challenger

分桶键建议为：

```text
hash(tenantId + appId + environment + experimentId + subjectStableKey) % 10000
```

实验配置保存分桶范围和盐值版本。线上 Champion 结果同步返回；Challenger 通过异步队列或独立 Flink 分支执行，不能占用 Champion 的 deadline。

## 31.6 效果指标计算

`DecisionFact`、`EvaluationFact` 和 `OutcomeLabel` 通过 `tenantId + decisionId` 关联。标签采用追加写并保留修订版本，查询时显式选择标签口径和成熟窗口。

核心计算：

```text
precision = TP / (TP + FP)
recall    = TP / (TP + FN)
fpr       = FP / (FP + TN)
```

ClickHouse 物化视图只做可重建投影。所有 API 响应必须返回 `sampleCount`、`labeledCount`、`labelCoverage`、`windowStart`、`windowEnd` 和 `labelMaturityAt`。

## 31.7 特征平台

### 31.7.1 存储分层

| 分层          | 建议组件                           | 用途                                    |
| ------------- | ---------------------------------- | --------------------------------------- |
| Registry      | MySQL                              | 特征定义、版本、Owner、审批和血缘元数据 |
| Online Store  | Redis Cluster，经 Redisson Adapter | 低延迟特征值、时间戳和版本              |
| Offline Store | S3/Paimon                          | 历史值、训练/回放和在线离线一致性       |
| Analytics     | ClickHouse                         | 新鲜度、缺失率、分布和质量趋势          |

统一特征键必须经过构造器：

```text
feature:{tenantId}:{workspaceId}:{appId}:{environment}:{entityType}:{entityIdHash}:{featureKey}:{version}
```

在线值包含 `value / eventTime / computedAt / writtenAt / featureVersion`。OnlineFeatureAdapter 根据新鲜度阈值返回 `FRESH / STALE / MISSING / ERROR`，由环境降级策略决定后续动作。

### 31.7.2 血缘与质量

血缘事件采用 OpenLineage 兼容模型，通过官方/主流 SDK Adapter 上报；控制面保存面向产品查询的投影。质量任务产生追加写指标，不直接修改特征定义。

## 31.8 名单平台

MySQL 保存名单元数据、导入任务和版本；大文件进入对象存储；生产命中结构由发布任务生成不可变快照并装载到 Redis 或本地内存索引。

名单发布流程：

```text
UPLOAD → VALIDATING → PREVIEW_READY → APPROVED → PREPARING → ACTIVE
                                      ↘ REJECTED
```

导入使用流式解析，限制文件大小、行数、列数和错误数量。敏感实体在接入边界进行 HMAC/Token 化，日志和错误文件不得回显原值。

命中结果结构包含 `listId / listVersion / entryType / matchType / reasonCode / effectiveAt / expiresAt`，进入 DecisionExplanation。

## 31.9 关系图谱

图存储通过 `RiskGraphPort` 隔离，PoC 对比 Neo4j Java Driver 与 Apache HugeGraph/NebulaGraph 主流 SDK；正式选型前完成吞吐、三跳延迟、批量写入、备份恢复、租户隔离和成本矩阵。

事实事件先进入 Kafka，再由 Graph Projector 幂等写入图存储。图边 ID 由 Scope、关系类型、两端实体和业务事实 ID 确定，重复事件不得创建重复边。

在线主链只读取预计算图特征，例如 `sharedDeviceAccountCount24h`，不执行实时多跳遍历。调查页面的图查询使用独立超时、深度、节点数和边数上限。

## 31.10 模型推理与漂移

模型推理通过 `ModelInferencePort` 接入：

- 轻量模型可使用 ONNX Runtime Java SDK 进程内 Adapter，必须限制模型大小、线程和推理时间。
- 独立模型服务通过版本化 HTTP/gRPC 契约接入，配置 deadline、熔断和有界重试。
- 模型注册和指标可对接 MLflow Adapter，但控制面仍保存 RiskFlow 权威发布状态。
- 任何模型异常都转换为 `MODEL_TIMEOUT / MODEL_UNAVAILABLE / MODEL_CONTRACT_MISMATCH`，由降级策略处理。

漂移计算分为输入漂移、评分漂移、概念漂移和效果衰减。PSI/KS 等统计任务在异步分析链路执行，不进入同步推理。

## 31.11 行业模板包

模板包使用版本化清单：

```yaml
apiVersion: riskflow.io/v1
kind: ScenarioTemplate
metadata:
  code: account-takeover
  version: 1.0.0
spec:
  eventSchemas: []
  featureDependencies: []
  listSchemas: []
  modelDependencies: []
  ruleSets: []
  degradationProfiles: []
  dashboards: []
  acceptanceCases: []
```

清单必须经过 JSON Schema 校验和签名验证。安装操作只创建租户 Scope 内的草稿资源，禁止直接激活生产版本。

## 31.12 企业专属资源编排

ResourceRoute 是业务运行时唯一资源解析入口：

```text
ResourceRouteResolver
  → KafkaRouteAdapter
  → FlinkRouteAdapter
  → RedisRouteAdapter
  → DatabaseRouteAdapter
  → ObjectStorageRouteAdapter
```

中间件操作只能使用 SDK Adapter：Kafka AdminClient、Flink REST/Java Client、Redisson、MySQL Connector/J、Kubernetes Java SDK、对象存储官方 SDK。业务域禁止直接创建客户端。

Temporal Saga 编排以下步骤：

1. 审批容量、区域、隔离等级和预算。
2. 创建 Topic/ACL、Flink Namespace/Deployment、Redis 和数据库资源。
3. 写入待激活 ResourceRoute 并完成健康校验。
4. 启动镜像、回填和消费位点追平。
5. 执行影子决策和数据对账。
6. 按租户环境灰度切换 Route 版本。
7. 观察后确认，或补偿回滚并清理未激活资源。

凭证只保存 SecretRef，不能进入数据库明文字段、工作流历史或日志。

## 31.13 核心数据对象

| 对象                                                           | 关键唯一性                                      |
| -------------------------------------------------------------- | ----------------------------------------------- |
| `experiment / experiment_version / experiment_run`             | Scope + experiment code/version/run ID          |
| `evaluation_dataset / evaluation_fact`                         | Scope + dataset version / run + source decision |
| `outcome_label / outcome_label_revision`                       | Scope + decision + label type + revision        |
| `feature_definition / feature_version`                         | Scope + feature key + version                   |
| `feature_lineage_edge / feature_quality_metric`                | Scope + feature version + source/metric window  |
| `risk_list / risk_list_version / risk_list_entry`              | Scope + list/version + entity hash              |
| `graph_projection_checkpoint`                                  | Scope + projector + partition                   |
| `model / model_version / model_deployment`                     | Scope + model/version/environment               |
| `scenario_template / template_version / template_installation` | template/version + tenant installation          |
| `resource_route / resource_route_version / provisioning_task`  | Scope + route version / idempotency key         |

数据库实现必须同时提供迁移、回滚说明、兼容策略和显式租户索引。

## 31.14 安全、隔离和可观测性

- 实验数据集、图查询、名单导入、模型和模板安装全部校验四级 Scope。
- 原始 IP、设备、地址和支付工具不得写入日志、图节点展示名或分析导出。
- 每次实验、发布、导入、标签修订和资源迁移写审计事件。
- 指标至少包含回放吞吐/失败、影子延迟、特征新鲜度、名单装载、图投影 lag、模型错误/漂移和资源编排阶段耗时。
- 专属资源的日志、指标、备份和密钥也必须使用独立租户标签与访问策略。

## 31.15 交付阶段

| 阶段 | 任务                           | 退出条件                              |
| ---- | ------------------------------ | ------------------------------------- |
| R1   | 仿真、历史回放、EvaluationFact | 同数据/同版本结果可复现，零生产副作用 |
| R2   | 效果指标与版本对比             | 指标口径、标签覆盖和动作迁移可追溯    |
| R3   | 特征注册、质量、血缘与名单版本 | 运行快照可引用不可变特征/名单版本     |
| R4   | 图谱投影与调查                 | 三跳查询受限、边幂等、Scope 隔离通过  |
| R5   | 模型注册、推理、漂移和标签闭环 | 模型可灰度、降级、回滚并关联标签      |
| R6   | 六类行业模板                   | DEV 安装、参数化、回放和升级通过      |
| R7   | 专属资源编排                   | 镜像、追平、灰度切流和回滚演练通过    |

## 31.16 验收门禁

- 相同数据集、特征快照和策略快照重复回放结果一致。
- 影子/Challenger 故障不影响 Champion 的延迟和结果。
- 指标查询不能跨租户，且无标签样本不进入精确率/召回率分母。
- 在线/离线特征抽样一致，过期和缺失按环境策略降级。
- 名单版本原子切换，导入失败不产生部分生效数据。
- 图投影重复、乱序和重放不产生重复边或跨 Scope 关系。
- 模型契约不兼容时 PREPARE 失败，旧版本继续服务。
- 专属资源迁移期间不丢事件、不重复计量、不污染其他租户，可在观察窗口内回滚。
