import { ApiOutlined, CopyOutlined } from '@ant-design/icons';
import { Button, Card, Col, Row, Segmented, Space, Tabs, Tag, Typography, message } from 'antd';
import { useMemo, useState } from 'react';
import { useScope } from '@/app/ScopeContext';
const { Title, Text, Paragraph } = Typography;

export default function DeveloperCenter() {
  const { scope } = useScope();
  const [language, setLanguage] = useState('cURL');
  const endpoint = `${location.origin}/api/v1/decisions`;
  const payload = useMemo(() => JSON.stringify({
    requestId: crypto.randomUUID(), decisionId: crypto.randomUUID(), eventId: crypto.randomUUID(),
    tenantId: scope.tenantId, workspaceId: scope.workspaceId, appId: scope.appId,
    environment: scope.environmentId, subjectId: 'user-10086', eventType: 'LOGIN',
    runtimeProfileVersion: 'v1', occurredAt: Date.now(), features: { ipRiskScore: 42 }, attributes: { channel: 'web' },
  }, null, 2), [scope]);
  const snippets: Record<string, string> = {
    cURL: `curl -X POST '${endpoint}' \\\n  -H 'Authorization: Bearer <access_token>' \\\n  -H 'Content-Type: application/json' \\\n  -H 'X-Request-Id: <uuid>' \\\n  --data '${payload.replace(/\n/g, '')}'`,
    JavaScript: `const response = await fetch('${endpoint}', {\n  method: 'POST',\n  headers: {\n    Authorization: 'Bearer <access_token>',\n    'Content-Type': 'application/json',\n    'X-Request-Id': crypto.randomUUID(),\n  },\n  body: JSON.stringify(${payload}),\n});`,
  };
  return <div className="page-stack page-reveal">
    <div className="developer-hero"><div><Text className="eyebrow">BUILD / INTEGRATE / OBSERVE</Text><Title>开发者中心</Title><Paragraph>当前作用域已写入示例。复制请求、替换短期访问令牌，即可开始联调。</Paragraph><Space><Tag color="green">OPENAPI 3.1</Tag><Tag>JSON SCHEMA</Tag><Tag>ASYNC EVENTS</Tag></Space></div><ApiOutlined /></div>
    <Row gutter={[16, 16]}><Col xs={24} xl={16}><Card className="code-card" title="在线决策请求" extra={<Segmented value={language} options={['cURL', 'JavaScript']} onChange={(value) => setLanguage(String(value))} />}><div className="code-toolbar"><span>POST /api/v1/decisions</span><Button type="text" icon={<CopyOutlined />} onClick={() => copy(snippets[language])}>复制</Button></div><pre>{snippets[language]}</pre></Card></Col>
      <Col xs={24} xl={8}><Card className="surface-card" title="接入检查"><div className="integration-list">{[
        ['01', '绑定可信作用域', `${scope.tenantId} / ${scope.appId}`], ['02', '创建最小权限凭证', '进入凭证管理并保存一次性密钥'], ['03', '设置幂等标识', '每个事件包含 eventId 或 decisionId'], ['04', '配置超时与降级', '客户端超时应小于业务链路预算'],
      ].map(([no, title, copy]) => <article key={no}><span>{no}</span><div><strong>{title}</strong><small>{copy}</small></div></article>)}</div></Card></Col></Row>
    <Card className="surface-card" title="契约速查"><Tabs items={[
      { key: 'headers', label: '请求头', children: <ContractTable rows={[['Authorization', 'Bearer 访问令牌'], ['X-Request-Id', '请求幂等与追踪标识'], ['X-Trace-Id', '跨服务链路追踪标识']]} /> },
      { key: 'scope', label: '作用域', children: <ContractTable rows={[['tenantId', scope.tenantId], ['workspaceId', scope.workspaceId], ['appId', scope.appId], ['environment', scope.environmentId]]} /> },
      { key: 'events', label: '事件规范', children: <ContractTable rows={[['eventId', '全局唯一且不可复用'], ['occurredAt', '毫秒时间戳'], ['features', '规则评估事实，不含敏感原始载荷']]} /> },
    ]} /></Card>
  </div>;
}
function ContractTable({ rows }: { rows: string[][] }) { return <div className="contract-table">{rows.map(([name, value]) => <div key={name}><code>{name}</code><Text>{value}</Text></div>)}</div>; }
function copy(value: string) { void navigator.clipboard.writeText(value).then(() => message.success('示例已复制')); }
