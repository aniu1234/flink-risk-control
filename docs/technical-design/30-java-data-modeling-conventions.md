# Java 数据模型与 Lombok 使用规范

> 状态：implemented（2026-08-19 起作为新增和改造代码的统一基线）  
> 适用范围：`contracts`、控制面、在线决策服务、Flink 数据面、配置分发服务与 Java SDK。

## 1. 目标

统一 Java 数据类型的可变性、相等性和序列化语义，避免为减少样板代码而把 DTO、Entity、领域对象和跨进程契约混为一类。

本规范不要求把所有 JavaBean 改成 `record`。类型选择首先由边界和生命周期决定，其次才考虑代码量。

## 2. 统一选择矩阵

| 类型                              | 默认实现                                            | 原因与约束                                                                  |
| --------------------------------- | --------------------------------------------------- | --------------------------------------------------------------------------- |
| 跨模块契约、命令、结果、事件快照  | `record`                                            | 明确不可变值语义；组件名保持协议字段名；集合必须防御性复制                  |
| API 请求/响应 DTO                 | `record`                                            | 适用于一次性构造且无需框架回填的对象；校验放在 Bean Validation 或紧凑构造器 |
| MyBatis / JPA 持久化对象          | 普通类 + `@Getter`、`@Setter`、`@NoArgsConstructor` | 保留框架实例化与属性回填；不得自动生成值相等和全字段日志                    |
| Spring 可变配置绑定对象           | 普通类 + 定向 Lombok                                | 保留 JavaBean 绑定语义；有构造器绑定需求时可改为 `record` 并单独验证        |
| 领域实体与聚合                    | 普通类 + 显式业务方法                               | 状态只能经领域行为变化；不公开全字段 Setter                                 |
| Flink 可变事件、状态对象          | 普通 POJO                                           | 只有确认目标 Flink 版本、State Schema 兼容和恢复测试后才能改为 `record`     |
| 凭证、令牌、MFA、恢复码等敏感对象 | 普通类 + 最小注解                                   | 禁止自动 `toString`；日志只允许脱敏标识和业务主键                           |

## 3. 禁止 `@Data`

项目生产代码和测试夹具统一禁止 Lombok `@Data`。它同时生成 Getter、Setter、`equals`、`hashCode` 和 `toString`，会带来三类隐式行为：

1. Entity 的相等性会随数据库字段变化，进入集合或缓存后容易失效。
2. 密钥哈希、令牌引用、手机号、原始 Payload 等字段可能被完整写入日志。
3. 领域对象获得无约束 Setter，绕过状态机和不变量。

格式门禁 `./scripts/format-check.sh` 会扫描全部 Java 文件并拒绝 `@Data`。确需值语义时优先使用 `record`；确需自定义相等性或日志表示时显式实现。

## 4. `record` 约束

- 组件顺序是 Java 构造器与二进制 API 的一部分；新增、删除或重排组件必须按契约变更评审。
- JSON 字段名必须与 OpenAPI、AsyncAPI、JSON Schema 或 Protobuf 定义一致，不得依赖临时别名掩盖协议漂移。
- `List`、`Set`、`Map`、数组和可变第三方对象必须在紧凑构造器中复制；只把引用声明为 `final` 不等于不可变。
- 不在 `record` 中放数据库 Entity、SDK 客户端、连接、线程或可变缓存。
- 构造校验只处理对象自身不变量；需要数据库、Redis、Kafka 或 HTTP 的校验进入 Application Service 或 Adapter。
- Java 原生序列化只用于现有兼容边界；跨进程协议仍以版本化 JSON Schema、OpenAPI、AsyncAPI 或 Protobuf 为准。

示例：

```java
public record RuntimeSnapshot(
        String tenantId,
        String workspaceId,
        String appId,
        String environment,
        List<RuleDefinition> rules) {
    public RuntimeSnapshot {
        rules = rules == null ? List.of() : List.copyOf(rules);
    }
}
```

## 5. 定向 Lombok 约束

基础设施可变对象使用最小注解集合：

```java
@Getter
@Setter
@NoArgsConstructor
@TableName("api_credential")
public class ApiCredentialEntity {
    // MyBatis persistence fields
}
```

- 默认不加 `@ToString`、`@EqualsAndHashCode`、`@Builder` 和 `@AllArgsConstructor`。
- Entity 需要相等性时，必须基于稳定业务标识显式实现并增加测试。
- 敏感对象如确需 `toString`，必须仅输出脱敏字段，且不得输出 secret、token、hash 或完整个人信息。
- Lombok 只减少框架适配层样板代码，不能替代领域行为、校验和契约定义。

## 6. 本次落地与兼容性

### Implemented

- 生产 Java 类型已移除 `@Data`，MyBatis Entity、查询投影和配置对象改为定向 Lombok。
- `RuleDefinition` 与 `RuntimeProfile` 已改为不可变 `record`；`RuntimeProfile.rules` 使用防御性复制。
- 已增加运行时快照的不可变性、必填作用域和规则字段契约测试。
- 格式检查脚本已增加 `@Data` 回归门禁。

### Compatibility

- Entity 与配置对象继续提供无参构造器和 JavaBean Getter/Setter，数据库映射与配置绑定方式不变。
- 移除 `@Data` 后不再自动提供全字段 `equals`、`hashCode`、`toString`；这是预期的安全和语义收敛。
- `RuleDefinition` 与 `RuntimeProfile` 的 JSON 字段名不变，但 Java 调用从 `getXxx()` 改为 `xxx()`，构造方式改为规范构造器。
- 两个运行时契约的 Java 源码与二进制 API 不向后兼容；升级消费者时必须同步编译。跨进程消费者应以版本化协议兼容性为准，不应依赖 Java 原生对象流。

### Planned

- 对仍采用可变 JavaBean 的事件和决策事实逐个完成 Schema、Flink State 与消费者兼容评估；未经恢复测试不做批量 `record` 化。
- 在契约发布流程中补充 JSON 序列化快照和跨版本消费者测试。
