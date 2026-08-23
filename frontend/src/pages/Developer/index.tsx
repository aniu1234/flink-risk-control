import {
  ApiOutlined,
  CloudServerOutlined,
  CopyOutlined,
  LinkOutlined,
  SafetyCertificateOutlined,
  SendOutlined,
} from '@ant-design/icons';
import {
  Alert,
  Button,
  Card,
  Col,
  Form,
  Input,
  InputNumber,
  List,
  Modal,
  Row,
  Segmented,
  Select,
  Space,
  Statistic,
  Table,
  Tabs,
  Tag,
  Typography,
  message,
} from 'antd';
import { useCallback, useEffect, useMemo, useState } from 'react';
import {
  createConnector,
  createWebhook,
  debugEvent,
  getIntegrationStatus,
  getManagedChannel,
  listConnectors,
  listDeliveries,
  listWebhooks,
  retryDelivery,
  validateConnector,
  webhookAction,
  type AccessStatus,
  type ConnectorView,
  type DeliveryView,
  type EventReceipt,
  type ManagedChannel,
  type WebhookView,
} from '@/api/integration';
import { useScope } from '@/app/ScopeContext';
import './integration-center.css';
const { Title, Text, Paragraph } = Typography;

type RiskScenario = {
  key: string;
  domain: string;
  title: string;
  summary: string;
  eventType: string;
  decisionPoint: string;
  mode: string;
  features: string[];
  rules: string[];
  actionFlow: string;
  event: {
    subjectType: string;
    subjectId: string;
    payload: Record<string, unknown>;
  };
};

const RISK_SCENARIOS: RiskScenario[] = [
  {
    key: 'account-login',
    domain: '账户安全',
    title: '异常登录与撞库防护',
    summary: '在密码校验通过后、签发登录会话前完成风险决策，识别失败风暴、高风险 IP 和异地设备。',
    eventType: 'LOGIN',
    decisionPoint: '签发 Token / Session 之前',
    mode: '同步决策 + 登录结果事件',
    features: ['loginFailures10m', 'ipRiskScore', 'deviceTrusted', 'geoVelocityKmh'],
    rules: ['失败次数 >= 5 → VERIFY', 'IP 风险分 >= 85 → BLOCK', '时空速度 > 900km/h 且设备不可信 → REVIEW'],
    actionFlow: 'ALLOW 登录 · VERIFY MFA · REVIEW 冻结会话并审核 · BLOCK 拒绝',
    event: {
      subjectType: 'USER',
      subjectId: 'sandbox-user-login-1001',
      payload: {
        success: true,
        loginFailures10m: 6,
        ipRiskScore: 88,
        deviceTrusted: false,
        geoVelocityKmh: 1260,
        channel: 'web',
      },
    },
  },
  {
    key: 'flash-sale',
    domain: '电商交易',
    title: '秒杀与机器抢购拦截',
    summary: '在创建订单和扣减库存前识别机器流量、设备多账号、IP 突发和新账号集中下单。',
    eventType: 'FLASH_SALE_ORDER',
    decisionPoint: '订单与库存事务之前',
    mode: '同步决策 + 下单事实事件',
    features: ['ordersLastMinute', 'deviceAccounts24h', 'ipRequests10s', 'stockBotScore'],
    rules: ['机器评分 >= 90 → BLOCK', 'IP 10 秒请求 >= 20 → LIMIT', '设备关联账号 >= 5 → VERIFY'],
    actionFlow: 'ALLOW 创建订单 · VERIFY 人机验证 · LIMIT 限流 · BLOCK 不占库存',
    event: {
      subjectType: 'USER',
      subjectId: 'sandbox-flash-user-1001',
      payload: {
        campaignId: 'campaign-2026-autumn',
        skuId: 'sku-10086',
        quantity: 1,
        ordersLastMinute: 4,
        deviceAccounts24h: 7,
        ipRequests10s: 26,
        stockBotScore: 94,
      },
    },
  },
  {
    key: 'coupon-abuse',
    domain: '营销反作弊',
    title: '优惠券薅羊毛识别',
    summary: '在领券资格通过后、真正发券前识别设备群控、IP 多账号和跨账号重复领取。',
    eventType: 'COUPON_CLAIM',
    decisionPoint: '优惠券发放之前',
    mode: '同步决策 + 领用结果事件',
    features: ['claims24h', 'deviceAccounts24h', 'ipAccounts1h', 'campaignCostFen'],
    rules: ['单用户领取 >= 3 → LIMIT', '设备关联账号 >= 8 → BLOCK', 'IP 一小时账号 >= 20 → REVIEW'],
    actionFlow: 'ALLOW 发券 · VERIFY 增加验证 · REVIEW 延迟到账 · BLOCK 拒绝发券',
    event: {
      subjectType: 'USER',
      subjectId: 'sandbox-coupon-user-1001',
      payload: {
        campaignId: 'coupon-new-user-2026',
        couponId: 'coupon-50-10',
        claims24h: 4,
        deviceAccounts24h: 12,
        ipAccounts1h: 27,
        campaignCostFen: 5000,
      },
    },
  },
  {
    key: 'payment-withdrawal',
    domain: '资金安全',
    title: '支付与提现交易风控',
    summary: '在创建支付指令或出款指令前识别异常金额、收款方风险、设备聚集和短时高频尝试。',
    eventType: 'WITHDRAWAL_SUBMIT',
    decisionPoint: '资金指令落库与出款之前',
    mode: '同步决策 + 资金结果回传',
    features: ['amountFen', 'attempts1h', 'deviceAccounts24h', 'payeeRiskScore'],
    rules: ['收款方风险分 >= 90 → BLOCK', '一小时尝试 >= 6 → REVIEW', '新设备大额交易 → VERIFY'],
    actionFlow: 'ALLOW 创建指令 · VERIFY 强认证 · REVIEW 人工审核 · BLOCK 拒绝交易',
    event: {
      subjectType: 'ACCOUNT',
      subjectId: 'sandbox-account-1001',
      payload: {
        transactionId: 'txn-sandbox-1001',
        amountFen: 288800,
        attempts1h: 7,
        deviceAccounts24h: 5,
        payeeRiskScore: 92,
        newDevice: true,
      },
    },
  },
];

export default function DeveloperCenter() {
  const { scope } = useScope(),
    [status, setStatus] = useState<AccessStatus>(),
    [channel, setChannel] = useState<ManagedChannel>(),
    [hooks, setHooks] = useState<WebhookView[]>([]),
    [deliveries, setDeliveries] = useState<DeliveryView[]>([]),
    [connectors, setConnectors] = useState<ConnectorView[]>([]),
    [loading, setLoading] = useState(true),
    [hookOpen, setHookOpen] = useState(false),
    [connectorOpen, setConnectorOpen] = useState(false),
    [activeTab, setActiveTab] = useState('overview'),
    [scenarioPayload, setScenarioPayload] = useState<string>();
  const load = useCallback(async () => {
    setLoading(true);
    try {
      const [s, c, h, d, n] = await Promise.all([
        getIntegrationStatus(scope),
        getManagedChannel(scope),
        listWebhooks(scope),
        listDeliveries(scope),
        listConnectors(scope),
      ]);
      setStatus(s);
      setChannel(c);
      setHooks(h);
      setDeliveries(d);
      setConnectors(n);
    } catch (e) {
      message.error(e instanceof Error ? e.message : '接入数据加载失败');
    } finally {
      setLoading(false);
    }
  }, [scope]);
  useEffect(() => {
    void load();
  }, [load]);
  return (
    <div className="page-stack page-reveal integration-center">
      <div className="developer-hero">
        <div>
          <Text className="eyebrow">BUILD / INTEGRATE / OBSERVE</Text>
          <Title>开发者接入中心</Title>
          <Paragraph>无需自建 MQ、Redis 或 MySQL。平台托管数据通道，业务只需通过 SDK 或 OpenAPI 上报事件。</Paragraph>
          <Space>
            <Tag color="green">MANAGED DATA PLANE</Tag>
            <Tag>JAVA / GO / NODE.JS</Tag>
            <Tag>HMAC WEBHOOK</Tag>
          </Space>
        </div>
        <ApiOutlined />
      </div>
      <Tabs
        activeKey={activeTab}
        onChange={setActiveTab}
        items={[
          {
            key: 'cases',
            label: '场景案例',
            children: (
              <ScenarioCatalog
                openDebugger={(payload) => {
                  setScenarioPayload(payload);
                  setActiveTab('debug');
                }}
              />
            ),
          },
          {
            key: 'overview',
            label: '接入状态',
            children: <Overview status={status} channel={channel} loading={loading} />,
          },
          {
            key: 'debug',
            label: '在线事件调试',
            children: <Debugger scope={scope} reload={load} initialPayload={scenarioPayload} />,
          },
          { key: 'sdk', label: 'SDK 与示例', children: <Sdk scope={scope} /> },
          {
            key: 'webhook',
            label: `Webhook ${hooks.length}`,
            children: (
              <Webhook
                rows={hooks}
                deliveries={deliveries}
                loading={loading}
                create={() => setHookOpen(true)}
                action={async (id, a) => {
                  await webhookAction(scope, id, a);
                  await load();
                }}
                retry={async (id) => {
                  await retryDelivery(scope, id);
                  await load();
                }}
              />
            ),
          },
          {
            key: 'connector',
            label: `Connector ${connectors.length}`,
            children: (
              <Connector
                rows={connectors}
                loading={loading}
                create={() => setConnectorOpen(true)}
                validate={async (id) => {
                  const r = await validateConnector(scope, id);
                  message.info(r.message);
                  await load();
                }}
              />
            ),
          },
        ]}
      />
      <HookModal
        open={hookOpen}
        close={() => setHookOpen(false)}
        submit={async (v) => {
          await createWebhook(scope, v);
          setHookOpen(false);
          await load();
        }}
      />
      <ConnectorModal
        open={connectorOpen}
        close={() => setConnectorOpen(false)}
        submit={async (v) => {
          await createConnector(scope, { ...v, config: JSON.parse(String(v.configJson)) });
          setConnectorOpen(false);
          await load();
        }}
      />
    </div>
  );
}

function ScenarioCatalog({ openDebugger }: { openDebugger: (payload: string) => void }) {
  const eventJson = (scenario: RiskScenario) =>
    JSON.stringify(
      {
        eventType: scenario.eventType,
        subjectType: scenario.event.subjectType,
        subjectId: scenario.event.subjectId,
        schemaVersion: 'v1',
        occurredAt: Date.now(),
        payload: scenario.event.payload,
      },
      null,
      2,
    );

  return (
    <Space direction="vertical" size={18} style={{ width: '100%' }}>
      <Alert
        showIcon
        type="info"
        message="页面只采集业务意图，RiskFlow 凭证必须保留在服务端"
        description="浏览器或 App 调用业务 API；业务后端/BFF 装载可信特征并调用 RiskFlow，再把 ALLOW、VERIFY、REVIEW、LIMIT、BLOCK 映射为页面状态。"
      />
      <div className="scenario-guide-strip">
        <div>
          <span>01 / PAGE</span>
          <strong>收集业务意图</strong>
          <p>页面提交 attemptId 与必要业务字段，不提交 Secret 和风险结论。</p>
        </div>
        <div>
          <span>02 / SERVER</span>
          <strong>装载可信上下文</strong>
          <p>后端补齐账户、设备、IP、频控、金额和活动权威数据。</p>
        </div>
        <div>
          <span>03 / DECIDE</span>
          <strong>同步决策与映射</strong>
          <p>使用稳定幂等键调用 Decision API，按动作进入放行、验证或审核。</p>
        </div>
        <div>
          <span>04 / FEEDBACK</span>
          <strong>回传实际结果</strong>
          <p>业务完成后上报成功、拒绝、欺诈或人工反馈，形成规则闭环。</p>
        </div>
      </div>
      <Row gutter={[18, 18]}>
        {RISK_SCENARIOS.map((scenario) => (
          <Col xs={24} xl={12} key={scenario.key}>
            <Card
              className="scenario-card"
              title={
                <Space>
                  <SafetyCertificateOutlined />
                  {scenario.title}
                </Space>
              }
              extra={<Tag color="orange">{scenario.domain}</Tag>}
            >
              <Paragraph>{scenario.summary}</Paragraph>
              <div className="scenario-meta-grid">
                <div>
                  <span>EVENT TYPE</span>
                  <code>{scenario.eventType}</code>
                </div>
                <div>
                  <span>DECISION POINT</span>
                  <strong>{scenario.decisionPoint}</strong>
                </div>
                <div>
                  <span>MODE</span>
                  <strong>{scenario.mode}</strong>
                </div>
              </div>
              <Text className="scenario-label">核心特征</Text>
              <div className="scenario-tags">
                {scenario.features.map((feature) => (
                  <Tag key={feature}>{feature}</Tag>
                ))}
              </div>
              <Text className="scenario-label">建议规则基线</Text>
              <ul className="scenario-rules">
                {scenario.rules.map((rule) => (
                  <li key={rule}>{rule}</li>
                ))}
              </ul>
              <div className="scenario-action-flow">{scenario.actionFlow}</div>
              <Space wrap>
                <Button type="primary" icon={<SendOutlined />} onClick={() => openDebugger(eventJson(scenario))}>
                  载入在线调试
                </Button>
                <Button icon={<CopyOutlined />} onClick={() => copy(eventJson(scenario))}>
                  复制事件 JSON
                </Button>
              </Space>
            </Card>
          </Col>
        ))}
      </Row>
      <Alert
        type="warning"
        showIcon
        message="模板不是已发布策略"
        description="阈值只用于 Sandbox 和方案评审。上线前必须使用本租户历史分布回放、配置超时与降级策略，并完成误杀率和跨租户隔离验收。完整说明见 docs/guides/typical-risk-scenarios.md。"
      />
    </Space>
  );
}

function Overview({ status, channel, loading }: { status?: AccessStatus; channel?: ManagedChannel; loading: boolean }) {
  return (
    <>
      <Row gutter={[16, 16]}>
        {[
          ['连接状态', status?.connectionState || 'UNKNOWN'],
          ['24h 事件', status?.events24h || 0],
          ['Schema 错误', status?.schemaErrors24h || 0],
          ['接入延迟', `${(status?.averageIngestLatencyMs || 0).toFixed(1)} ms`],
        ].map(([title, value]) => (
          <Col xs={12} lg={6} key={title}>
            <Card loading={loading}>
              <Statistic title={title} value={value} />
            </Card>
          </Col>
        ))}
      </Row>
      <Card
        className="channel-card"
        loading={loading}
        title={
          <Space>
            <CloudServerOutlined />
            托管数据通道
          </Space>
        }
      >
        <div className="channel-grid">
          <Info l="模式" v={channel?.mode} />
          <Info l="隔离" v={channel?.isolationLevel} />
          <Info l="资源路由" v={channel?.resourceRouteId} />
          <Info l="最大 QPS" v={channel?.maxQps} />
          <Info l="事件 Topic" v={channel?.ingressTopic} />
          <Info l="事实 Topic" v={channel?.decisionFactTopic} />
          <Info l="DLQ Topic" v={channel?.dlqTopic} />
          <Info l="Redis Namespace" v={channel?.redisNamespace} />
        </div>
      </Card>
      {status?.connectionState === 'NOT_CONNECTED' && (
        <Alert
          showIcon
          type="info"
          message="尚未收到业务事件"
          description="进入在线事件调试器发送 Sandbox 事件，或复制三语言 SDK 示例。"
        />
      )}
    </>
  );
}
function Debugger({
  scope,
  reload,
  initialPayload,
}: {
  scope: any;
  reload: () => Promise<void>;
  initialPayload?: string;
}) {
  const [payload, setPayload] = useState(
      JSON.stringify(
        {
          eventType: 'LOGIN',
          subjectType: 'USER',
          subjectId: 'sandbox-user-1001',
          schemaVersion: 'v1',
          occurredAt: Date.now(),
          payload: { success: false, ipRiskScore: 72, channel: 'sandbox' },
        },
        null,
        2,
      ),
    ),
    [receipt, setReceipt] = useState<EventReceipt>(),
    [busy, setBusy] = useState(false);
  useEffect(() => {
    if (initialPayload) {
      setPayload(initialPayload);
      setReceipt(undefined);
    }
  }, [initialPayload]);
  const send = async () => {
    setBusy(true);
    try {
      setReceipt(await debugEvent(scope, JSON.parse(payload)));
      message.success('事件已进入托管接入链路');
      await reload();
    } catch (e) {
      message.error(e instanceof Error ? e.message : '发送失败');
    } finally {
      setBusy(false);
    }
  };
  return (
    <Row gutter={[16, 16]}>
      <Col xs={24} xl={15}>
        <Card title="Sandbox 事件">
          <Input.TextArea
            className="event-editor"
            value={payload}
            onChange={(e) => setPayload(e.target.value)}
            rows={17}
          />
          <Button type="primary" icon={<SendOutlined />} loading={busy} onClick={() => void send()}>
            发送调试事件
          </Button>
        </Card>
      </Col>
      <Col xs={24} xl={9}>
        <Card title="校验回执">
          {receipt ? (
            <>
              <Tag color={receipt.validationStatus === 'OK' ? 'green' : 'red'}>{receipt.validationStatus}</Tag>
              <Info l="eventId" v={receipt.eventId} />
              <Info l="是否重复" v={String(receipt.duplicate)} />
              {receipt.validationErrors.map((x) => (
                <Alert key={x.code + x.field} type="error" message={`${x.field}: ${x.message}`} />
              ))}
            </>
          ) : (
            <div className="receipt-empty">
              <SendOutlined />
              <p>发送后显示 Schema、幂等和接入回执</p>
            </div>
          )}
        </Card>
      </Col>
    </Row>
  );
}
function Sdk({ scope }: { scope: any }) {
  const [lang, setLang] = useState('Java'),
    base = `${location.protocol}//${location.hostname}:8081`;
  const snippets = useMemo(
    () => ({
      Java: `try (var client = new RiskFlowClient("${base}", "<keyId>", "<clientSecret>")) {\n  client.ingest(Event.of("LOGIN", "user-1001", Map.of("success", false)));\n}`,
      Go: `client := riskflow.NewClient("${base}", "<keyId>", "<clientSecret>")\nreceipt, err := client.Ingest(ctx, riskflow.Event{EventType: "LOGIN", SubjectID: "user-1001", Payload: map[string]any{"success": false}})`,
      Node: `const client = new RiskFlowClient({ baseUrl: '${base}', keyId: '<keyId>', clientSecret: '<clientSecret>' });\nawait client.events.ingest({ eventType: 'LOGIN', subjectId: 'user-1001', payload: { success: false } });`,
    }),
    [base],
  );
  return (
    <Row gutter={[16, 16]}>
      <Col xs={24} xl={16}>
        <Card
          title="官方 SDK"
          extra={<Segmented value={lang} options={['Java', 'Go', 'Node']} onChange={(v) => setLang(String(v))} />}
        >
          <div className="code-toolbar">
            <span>POST /openapi/v1/events/ingest</span>
            <Button type="text" icon={<CopyOutlined />} onClick={() => copy(snippets[lang as keyof typeof snippets])}>
              复制
            </Button>
          </div>
          <pre>{snippets[lang as keyof typeof snippets]}</pre>
        </Card>
      </Col>
      <Col xs={24} xl={8}>
        <Card title="可信作用域">
          <Info l="tenantId" v={scope.tenantId} />
          <Info l="workspaceId" v={scope.workspaceId} />
          <Info l="appId" v={scope.appId} />
          <Info l="environment" v={scope.environmentId} />
          <Alert
            type="warning"
            showIcon
            message="Scope 由凭证解析"
            description="SDK 请求体中的 Scope 只做一致性校验。"
          />
        </Card>
      </Col>
    </Row>
  );
}
function Webhook({
  rows,
  deliveries,
  loading,
  create,
  action,
  retry,
}: {
  rows: WebhookView[];
  deliveries: DeliveryView[];
  loading: boolean;
  create: () => void;
  action: (id: string, a: string) => Promise<void>;
  retry: (id: string) => Promise<void>;
}) {
  return (
    <Space direction="vertical" size={16} style={{ width: '100%' }}>
      <Card
        title="结果回传端点"
        extra={
          <Button type="primary" onClick={create}>
            新增 Webhook
          </Button>
        }
      >
        <List
          loading={loading}
          dataSource={rows}
          renderItem={(x) => (
            <List.Item
              actions={[
                <Button key="a" onClick={() => void action(x.webhookId, x.status === 'ACTIVE' ? 'pause' : 'resume')}>
                  {x.status === 'ACTIVE' ? '暂停' : '恢复'}
                </Button>,
              ]}
            >
              <List.Item.Meta
                avatar={<LinkOutlined />}
                title={
                  <Space>
                    {x.endpointName}
                    <Tag>{x.status}</Tag>
                  </Space>
                }
                description={`${x.callbackUrl} · ${x.signatureAlgorithm} · 重试 ${x.maxRetries}`}
              />
            </List.Item>
          )}
        />
      </Card>
      <Card title="投递记录">
        <Table
          rowKey="deliveryId"
          loading={loading}
          dataSource={deliveries}
          columns={[
            { title: '事件', dataIndex: 'eventType' },
            { title: '状态', dataIndex: 'deliveryStatus', render: (v) => <Tag>{v}</Tag> },
            { title: '重试', render: (_, r) => `${r.retryCount}/${r.maxRetryCount}` },
            { title: 'HTTP', dataIndex: 'responseStatusCode' },
            {
              title: '操作',
              render: (_, r) => (
                <Button
                  disabled={!['FAILED', 'DLQ'].includes(r.deliveryStatus)}
                  onClick={() => void retry(r.deliveryId)}
                >
                  人工重试
                </Button>
              ),
            },
          ]}
          pagination={{ pageSize: 8 }}
        />
      </Card>
    </Space>
  );
}
function Connector({
  rows,
  loading,
  create,
  validate,
}: {
  rows: ConnectorView[];
  loading: boolean;
  create: () => void;
  validate: (id: string) => Promise<void>;
}) {
  return (
    <Card
      title="企业 Connector"
      extra={
        <Button type="primary" onClick={create}>
          新增 Connector
        </Button>
      }
    >
      <Alert
        className="connector-note"
        type="info"
        showIcon
        message="配置校验不等于网络连通"
        description="真实连通测试由受控网络中的 Connector Runner 执行。"
      />
      <List
        loading={loading}
        dataSource={rows}
        renderItem={(x) => (
          <List.Item
            actions={[
              <Button key="v" onClick={() => void validate(x.connectorId)}>
                校验配置
              </Button>,
            ]}
          >
            <List.Item.Meta
              avatar={<CloudServerOutlined />}
              title={
                <Space>
                  {x.connectorName}
                  <Tag>{x.connectorType}</Tag>
                  <Tag color={x.status === 'READY' ? 'green' : 'orange'}>{x.status}</Tag>
                </Space>
              }
              description={`${x.direction} · ${x.secretRef} · ${x.lastValidationStatus}`}
            />
          </List.Item>
        )}
      />
    </Card>
  );
}
function HookModal({
  open,
  close,
  submit,
}: {
  open: boolean;
  close: () => void;
  submit: (v: Record<string, unknown>) => Promise<void>;
}) {
  const [f] = Form.useForm();
  return (
    <Modal open={open} title="新增 Webhook" onCancel={close} onOk={() => f.validateFields().then(submit)}>
      <Form
        form={f}
        layout="vertical"
        initialValues={{
          eventTypes: ['DECISION_COMPLETED'],
          secretRef: 'env://RISKFLOW_WEBHOOK_SECRET',
          timeoutMs: 3000,
          maxRetries: 12,
        }}
      >
        <Form.Item name="endpointName" label="端点名称" rules={[{ required: true }]}>
          <Input />
        </Form.Item>
        <Form.Item name="callbackUrl" label="HTTPS 回调地址" rules={[{ required: true, type: 'url' }]}>
          <Input />
        </Form.Item>
        <Form.Item name="eventTypes" label="事件类型">
          <Select mode="tags" />
        </Form.Item>
        <Form.Item name="secretRef" label="签名密钥引用" rules={[{ required: true }]}>
          <Input />
        </Form.Item>
        <Space>
          <Form.Item name="timeoutMs" label="超时 ms">
            <InputNumber min={500} />
          </Form.Item>
          <Form.Item name="maxRetries" label="最大重试">
            <InputNumber min={0} max={20} />
          </Form.Item>
        </Space>
      </Form>
    </Modal>
  );
}
function ConnectorModal({
  open,
  close,
  submit,
}: {
  open: boolean;
  close: () => void;
  submit: (v: Record<string, unknown>) => Promise<void>;
}) {
  const [f] = Form.useForm();
  return (
    <Modal open={open} title="新增 Connector" onCancel={close} onOk={() => f.validateFields().then(submit)} width={680}>
      <Form
        form={f}
        layout="vertical"
        initialValues={{
          connectorType: 'KAFKA',
          direction: 'SOURCE',
          secretRef: 'vault://riskflow/connectors/customer-a',
          configJson: JSON.stringify(
            { bootstrapServers: 'kafka.example.com:9093', topics: ['risk-events'], securityProtocol: 'SASL_SSL' },
            null,
            2,
          ),
        }}
      >
        <Form.Item name="connectorName" label="名称" rules={[{ required: true }]}>
          <Input />
        </Form.Item>
        <Form.Item name="connectorType" label="类型">
          <Segmented options={['KAFKA', 'MYSQL_CDC', 'OBJECT_STORAGE']} />
        </Form.Item>
        <Form.Item name="direction" label="方向">
          <Segmented options={['SOURCE', 'SINK']} />
        </Form.Item>
        <Form.Item name="secretRef" label="密钥引用">
          <Input />
        </Form.Item>
        <Form.Item name="configJson" label="非敏感配置 JSON">
          <Input.TextArea rows={8} />
        </Form.Item>
      </Form>
    </Modal>
  );
}
function Info({ l, v }: { l: string; v: unknown }) {
  return (
    <div className="integration-info">
      <span>{l}</span>
      <code>{v === undefined || v === null || v === '' ? '—' : String(v)}</code>
    </div>
  );
}
function copy(v: string) {
  void navigator.clipboard.writeText(v).then(() => message.success('示例已复制'));
}
