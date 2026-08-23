# RiskFlow Helm Chart

该 Chart 部署当前可执行的四个应用工作负载：

- `control`：控制面、身份、规则、发布与 Outbox。
- `online`：在线决策和运行时快照消费。
- `worker`：DecisionFact 持久化、计量和 DLQ。
- `analytics`：ClickHouse 投影和查询 API。

`riskflow-config-distributor` 当前是 Online 引用的 Kafka SDK 组件，没有独立启动入口，因此不创建虚假的独立 Deployment。`flink.enabled=true` 时额外创建 Apache Flink Kubernetes Operator 管理的 `FlinkDeployment`。

## 前置条件

- Kubernetes `1.29+`、Helm `3.14+`。
- 已准备应用镜像；默认仓库名只是约定占位符。
- 已部署 MySQL、Redis、Kafka 和 ClickHouse，Chart 不托管有状态中间件。
- 启用 `gateway` 前安装 Gateway API CRD 和 Gateway Controller。
- 启用 `flink` 前安装 Apache Flink Kubernetes Operator；当前 CR 使用 `flink.apache.org/v1beta1`。

Flink Operator 官方将 `FlinkDeployment` 定义为 Application/Session 集群入口，版本能力取决于已安装 Operator。启用前必须确认 Operator 支持 values 中的 `flinkVersion`。

## Secret

生产环境推荐由 External Secrets 或平台密钥系统创建 `riskflow-runtime-secrets`：

```yaml
apiVersion: v1
kind: Secret
metadata:
  name: riskflow-runtime-secrets
type: Opaque
stringData:
  mysql-username: replace-me
  mysql-password: replace-me
  redis-password: replace-me
  clickhouse-username: replace-me
  clickhouse-password: replace-me
  jwt-secret: replace-with-at-least-32-bytes
  internal-service-assertion: replace-with-at-least-32-random-bytes
  identity-exchange-secret: replace-with-at-least-32-random-bytes
  analytics-internal-api-token: replace-with-random-service-token
  mfa-encryption-key: replace-with-base64-encoded-32-byte-key
```

`mfa-encryption-key` 必须是 Base64 编码的 32 字节随机 AES 密钥，例如可由受控密钥系统生成。该密钥只注入 `control`，轮换前必须先制定已有 TOTP Secret 的重加密方案，禁止直接替换导致用户因子不可解密。

`internal-service-assertion` 用于 Control、Online 与 Flink 的内部回调认证；`identity-exchange-secret` 用于 IdP 身份交换；`analytics-internal-api-token` 只用于集群内 Analytics 查询。三者不得复用，也不得通过 Gateway 暴露。升级既有 Secret 时必须先补齐这些键，否则相关调用会按 fail-closed 拒绝。

本地临时环境也可设置 `runtimeSecret.create=true` 并通过私有 values 文件传值；禁止提交该文件。

## 安装

```bash
helm upgrade --install riskflow ./infra/helm/riskflow \
  --namespace riskflow \
  --create-namespace \
  -f values.production.yaml
```

关键覆盖项：

```yaml
global:
  imageRegistry: registry.example.com

externalServices:
  mysql:
    host: mysql.example.internal
    port: 3306
    database: flink_risk
  redis:
    host: redis.example.internal
  kafka:
    bootstrapServers: kafka.example.internal:9092
  clickhouse:
    jdbcUrl: jdbc:clickhouse:http://clickhouse.example.internal:8123/riskflow

services:
  online:
    autoscaling:
      enabled: true
      minReplicas: 3
      maxReplicas: 20
```

## Flink 边界

Chart 默认关闭 Flink。Runtime ACK 的内部服务断言已通过环境变量注入，禁止放进 `flink.jobArgs`；其余连接参数仍主要通过命令行参数读取。生产启用还必须将 checkpoint/savepoint URI 替换为真实的持久化对象存储地址。

Apache Flink Kubernetes Operator 安装与 CRD 说明：

- https://nightlies.apache.org/flink/flink-kubernetes-operator-docs-release-1.15/docs/operations/helm/
- https://nightlies.apache.org/flink/flink-kubernetes-operator-docs-main/docs/custom-resource/overview/

## 设计约束

- Secret 与非敏感连接信息分离，默认引用外部 Secret。
- Pod 默认非 root、禁用 ServiceAccount Token、只读根文件系统并使用独立 `/tmp`。
- 默认配置滚动更新、资源边界和 PDB；HPA、NetworkPolicy、Gateway API 按环境开启。
- 探针暂用 TCP。应用接入 Spring Boot Actuator 后应改为独立的 startup/readiness/liveness HTTP 端点。
