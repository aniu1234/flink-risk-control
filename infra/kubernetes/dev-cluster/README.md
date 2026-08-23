# RiskFlow 开发集群部署

本目录用于没有动态存储类、资源较小的 ARM64 Kubernetes 开发或验收集群。

- RiskFlow 控制面、在线决策、异步 Worker 和分析服务均为单副本。
- MySQL 与 Redis 固定在 `s1`，Kafka 与 ClickHouse 固定在 `s2`。
- 中间件数据使用节点本地目录 `/var/lib/riskflow/*`，节点故障不会自动迁移。
- 密钥通过集群 Secret 注入，清单中不保存任何真实凭据。
- SaaS 前端、控制面和在线决策分别通过 NodePort `30089`、`30088`、`30090` 暴露。
- Flink 使用不依赖 Operator CRD 的 Kubernetes Application 模式，Web UI 通过 NodePort `30081` 暴露。
- Gateway API、Flink Operator 和 NetworkPolicy 默认关闭，待集群安装相应控制器后再启用。

Flink 作业部署前先构建 Job 包和 ARM64 镜像：

```bash
mvn -pl streaming/riskflow-flink-job -am package -DskipTests
docker build --platform linux/arm64 \
  -f infra/docker/Dockerfile.flink-job \
  -t riskflow/flink-job:2.0.1-k8s.1 .
kubectl apply -n riskflow -f infra/kubernetes/dev-cluster/flink-standalone.yaml
```

`flink-standalone.yaml` 将 JobManager 和 TaskManager 固定在 `s2`，使两者共享
`/var/lib/riskflow/flink-state`。这是开发集群约束；生产环境必须改为 Flink Operator、
高可用元数据和 S3/OSS 等共享持久化存储。

该拓扑只适合开发、演示和验收。生产环境必须替换为高可用托管中间件或具备备份、反亲和、动态存储和恢复演练的集群化部署。
