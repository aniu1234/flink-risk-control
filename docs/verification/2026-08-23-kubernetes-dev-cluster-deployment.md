# Kubernetes 开发集群部署记录（2026-08-23）

## 结论

RiskFlow 已部署到三节点 ARM64 Kubernetes 集群的 `riskflow` Namespace。Helm Release `riskflow` 状态为 `deployed`，SaaS 前端和 8 个后端及中间件 Pod 均处于 `Running/Ready`。

本次部署定位为开发、演示和验收环境，不是生产高可用拓扑。

## 已部署能力

| 组件            | 工作负载    | 副本 | 节点/调度        | 镜像                                       |
| --------------- | ----------- | ---: | ---------------- | ------------------------------------------ |
| SaaS 前端       | Deployment  |    1 | 工作节点动态调度 | `riskflow/frontend:2.0.1-k8s.2`            |
| 控制面          | Deployment  |    1 | 工作节点动态调度 | `riskflow/control:2.0.1-k8s`               |
| 在线决策        | Deployment  |    1 | 工作节点动态调度 | `riskflow/online:2.0.1-k8s`                |
| 异步 Worker     | Deployment  |    1 | 工作节点动态调度 | `riskflow/worker:2.0.1-k8s`                |
| 分析服务        | Deployment  |    1 | 工作节点动态调度 | `riskflow/analytics:2.0.1-k8s.1`           |
| MySQL 8.4       | StatefulSet |    1 | `s1`             | `mysql:8.4`                                |
| Redis 8.2       | StatefulSet |    1 | `s1`             | `redis:8.2-alpine`                         |
| Kafka 8.1 KRaft | StatefulSet |    1 | `s2`             | `confluentinc/cp-kafka:8.1.4`              |
| ClickHouse 26.3 | StatefulSet |    1 | `s2`             | `clickhouse/clickhouse-server:26.3-alpine` |

## 访问入口

| 入口              | 地址                       | 验证结果                 |
| ----------------- | -------------------------- | ------------------------ |
| SaaS 官网与控制台 | `http://10.211.55.7:30089` | 首页 200，`/healthz` 200 |
| 控制面 API        | `http://10.211.55.7:30088` | 未认证请求 401           |
| 在线决策 API      | `http://10.211.55.7:30090` | 无凭证请求 401           |

前端通过同源 `/api/` 代理控制面，通过 `/openapi/` 代理在线决策，浏览器不需要跨域配置。

## 数据与依赖验证

- MySQL 初始化脚本执行完成，`riskflow_saas` 当前包含 99 张表。
- Redis 认证连接返回 `PONG`。
- ClickHouse `riskflow` 数据库包含决策事实投影表。
- Kafka 已创建 10 个 Topic，包括事件接入、迟到事件、决策事实、DLQ 和配置命令 Topic。
- 运行密钥在集群内随机生成并保存到 `riskflow-runtime-secrets` 与 `riskflow-dependency-secrets`，仓库和本文档不保存真实值。
- 当前业务库为空，尚未创建租户、成员、应用或平台用户。进入租户控制台前仍需完成上游 IdP 接入和租户入驻流程。

## 本次部署发现并修复的问题

1. Helm Schema 原先在引用已有 Secret 时仍校验空白密钥占位符，现已改为按 `runtimeSecret.create` 条件校验。
2. 在线决策 Deployment 原先遗漏 Redis 环境变量，现已从统一外部服务配置和 Runtime Secret 注入。
3. 分析服务继承到 SLF4J 1.7，与 Spring Boot 3 日志实现冲突，现固定为 SLF4J 2.0.9。
4. Kafka 节点本地数据目录属主不匹配，现由受限初始化容器完成目录准备。
5. 前端 Nginx 改为 UID/GID 101 非 root 运行，PID 和临时目录迁移到 `/tmp`，容器不保留 Linux capabilities。
6. Vite 手工依赖分包导致 `rc-menu` 与 `rc-util` 形成跨 Chunk 循环初始化，现改为由 Rolldown 按模块图自动分包，消除首页白屏。

## 仍未启用的生产能力

- 集群没有 StorageClass，中间件数据使用 `/var/lib/riskflow/*` 节点本地目录；节点故障时不会自动迁移。
- MySQL、Redis、Kafka、ClickHouse 和 RiskFlow 服务均为单副本，没有高可用或自动故障转移。
- 集群没有 Gateway API Controller、证书控制器和域名，当前入口是 HTTP NodePort，没有 TLS。
- 集群没有 Flink Kubernetes Operator，因此本次没有创建 `FlinkDeployment`。
- NetworkPolicy 和指标 API 尚未启用，未配置 HPA、集中日志、告警、备份和恢复演练。

生产上线前必须先补齐动态存储、TLS Ingress/Gateway、中间件高可用、Flink Operator、网络隔离、可观测性、备份恢复和 IdP/OIDC 集成。

## 可重复部署文件

- Helm Chart：`infra/helm/riskflow`
- 开发集群依赖与覆盖值：`infra/kubernetes/dev-cluster`
- Spring 服务镜像：`infra/docker/Dockerfile.spring-service`
- 前端镜像与 Nginx 配置：`infra/docker/Dockerfile.frontend`、`infra/docker/nginx-main.conf`、`infra/docker/nginx-riskflow.conf`
