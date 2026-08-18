# 18. 认证与会话边界

## 18.1 第一版链路

```mermaid
sequenceDiagram
    participant IdP as 外部身份认证/IdP
    participant API as riskflow-control
    participant DB as MySQL identity_session
    participant App as 业务 API

    IdP->>API: 已认证身份交换 memberId + scope
    API->>DB: 校验 ACTIVE member/user 与租户资源关系
    API->>API: Nimbus JOSE SDK 签发 HS256 JWT
    API->>DB: 保存 sessionId、JTI、过期时间
    API-->>IdP: Bearer accessToken
    IdP->>App: Authorization: Bearer accessToken
    App->>API: JWT 过滤器验签 + JTI 有效性查询
    API->>API: 注入不可伪造 TenantContext
    API-->>App: 进入业务权限链
```

## 18.2 约束

- Token 只保存 JTI、用户、会员、租户和作用域声明，数据库不保存原始 Token。
- Token 使用 Nimbus JOSE SDK 签发和验签，密钥通过 `RISKFLOW_JWT_SECRET` 注入，长度至少 32 字节。
- `TenantContext` 只能由认证过滤器从已验签声明创建，禁止从请求体或 `X-Tenant-Id` 等客户端 Header 创建。
- 过滤器同时检查签名、issuer、过期时间、`identity_session.is_active` 和 JTI 归属，注销后立即失效。
- 会话交换接口是外部 IdP/密码认证完成后的边界，不在本模块伪造登录成功。
- 会员生命周期为 `PENDING -> ACTIVE -> DISABLED/EXPIRED`，只有 `ACTIVE` 会员允许签发会话。
- 管理员先生成短期邀请 JWT，成员消费邀请后绑定 `identityProvider/providerSubject`；会话交换必须再次匹配该外部身份主体。
- 当前过滤器每次请求查询 MySQL，后续应通过 Redisson SDK 缓存会话状态，并保留撤销后的短 TTL 传播窗口。
