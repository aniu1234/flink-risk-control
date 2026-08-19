import { ApiOutlined, CloudServerOutlined, CopyOutlined, LinkOutlined, SendOutlined } from '@ant-design/icons';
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
export default function DeveloperCenter() {
  const { scope } = useScope(),
    [status, setStatus] = useState<AccessStatus>(),
    [channel, setChannel] = useState<ManagedChannel>(),
    [hooks, setHooks] = useState<WebhookView[]>([]),
    [deliveries, setDeliveries] = useState<DeliveryView[]>([]),
    [connectors, setConnectors] = useState<ConnectorView[]>([]),
    [loading, setLoading] = useState(true),
    [hookOpen, setHookOpen] = useState(false),
    [connectorOpen, setConnectorOpen] = useState(false);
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
        items={[
          {
            key: 'overview',
            label: '接入状态',
            children: <Overview status={status} channel={channel} loading={loading} />,
          },
          { key: 'debug', label: '在线事件调试', children: <Debugger scope={scope} reload={load} /> },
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
function Debugger({ scope, reload }: { scope: any; reload: () => Promise<void> }) {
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
