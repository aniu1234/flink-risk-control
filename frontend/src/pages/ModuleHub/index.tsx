import {
  AlertOutlined,
  AreaChartOutlined,
  BellOutlined,
  CheckCircleFilled,
  ClockCircleOutlined,
  CustomerServiceOutlined,
  DatabaseOutlined,
  FileSearchOutlined,
  FundOutlined,
  PieChartOutlined,
  WalletOutlined,
  WarningOutlined,
} from '@ant-design/icons';
import { Card, Col, Progress, Row, Segmented, Space, Tag, Timeline, Typography } from 'antd';
import type { ReactNode } from 'react';
const { Title, Text } = Typography;

interface HubConfig {
  eyebrow: string;
  title: string;
  copy: string;
  status: string;
  metrics: Array<{ icon: ReactNode; label: string; value: string; note: string }>;
  lanes: Array<{ title: string; copy: string; state: string }>;
}

const riskConfig: HubConfig = {
  eyebrow: 'RISK OPERATIONS / PRODUCT PREVIEW',
  title: '风险运营',
  copy: '案件、名单、处置与审计闭环的统一工作台。当前控制面尚未提供安全的租户级案件查询接口。',
  status: '数据接口规划中',
  metrics: [
    { icon: <AlertOutlined />, label: '待处置案件', value: '—', note: '等待案件中心 API' },
    { icon: <WarningOutlined />, label: '高风险命中', value: '—', note: '等待实时聚合 API' },
    { icon: <CheckCircleFilled />, label: '今日已闭环', value: '—', note: '等待处置审计 API' },
  ],
  lanes: [
    { title: '案件中心', copy: '分派、认领、升级与处置 SLA', state: 'PLANNED' },
    { title: '名单与标签', copy: '黑白灰名单、有效期与变更审计', state: 'PLANNED' },
    { title: '调查工作台', copy: '关联事实、策略命中和人工结论', state: 'PLANNED' },
  ],
};
const analyticsConfig: HubConfig = {
  eyebrow: 'ANALYTICS / PRODUCT PREVIEW',
  title: '数据分析',
  copy: '围绕决策事实构建趋势、漏斗和策略效果分析；不会用演示数据伪装线上指标。',
  status: '查询面规划中',
  metrics: [
    { icon: <AreaChartOutlined />, label: '决策请求', value: '—', note: '等待 OLAP 查询 API' },
    { icon: <PieChartOutlined />, label: '风险分布', value: '—', note: '等待租户级聚合 API' },
    { icon: <FundOutlined />, label: '策略命中率', value: '—', note: '等待策略效果 API' },
  ],
  lanes: [
    { title: '实时大盘', copy: 'QPS、风险等级、动作与延迟', state: 'PLANNED' },
    { title: '策略效果', copy: '命中、误杀、漏放和版本对比', state: 'PLANNED' },
    { title: '数据导出', copy: '按作用域异步导出并审计', state: 'PLANNED' },
  ],
};
const usageConfig: HubConfig = {
  eyebrow: 'METERING / PRODUCT PREVIEW',
  title: '用量与账单',
  copy: '配额、计量、账单和成本预警入口。金额与用量仅在计量查询契约上线后展示。',
  status: '计量接口规划中',
  metrics: [
    { icon: <DatabaseOutlined />, label: '本月决策量', value: '—', note: '等待计量快照 API' },
    { icon: <WalletOutlined />, label: '预估费用', value: '—', note: '等待账单 API' },
    { icon: <ClockCircleOutlined />, label: '账期', value: '—', note: '等待租户套餐 API' },
  ],
  lanes: [
    { title: '配额看板', copy: '决策量、QPS、应用和成员上限', state: 'PLANNED' },
    { title: '账单明细', copy: '账期、计费项、折扣与税费', state: 'PLANNED' },
    { title: '成本告警', copy: '阈值通知与预算控制', state: 'PLANNED' },
  ],
};

export const RiskOperations = () => (
  <ModuleHub config={riskConfig}>
    <CasePreview />
  </ModuleHub>
);
export const Analytics = () => (
  <ModuleHub config={analyticsConfig}>
    <AnalyticsPreview />
  </ModuleHub>
);
export const UsageBilling = () => (
  <ModuleHub config={usageConfig}>
    <UsagePreview />
  </ModuleHub>
);

export function Support() {
  return (
    <div className="page-stack page-reveal">
      <div className="page-heading">
        <div>
          <Text className="eyebrow">SERVICE DESK / PRODUCT PREVIEW</Text>
          <Title level={2}>通知与工单</Title>
          <Text type="secondary">统一承接平台通知、服务请求和问题升级；当前仅展示产品信息架构。</Text>
        </div>
        <Tag color="gold">接口规划中</Tag>
      </div>
      <Row gutter={[16, 16]}>
        <Col xs={24} lg={15}>
          <Card className="surface-card" title="消息收件箱">
            <div className="notification-preview">
              {[
                ['SECURITY', '凭证即将到达轮换周期', '等待通知中心 API 后启用'],
                ['RELEASE', '生产发布审批结果', '等待事件订阅与已读状态 API'],
                ['BILLING', '用量接近套餐配额', '等待计量告警 API'],
              ].map(([type, title, copy]) => (
                <article key={type}>
                  <span>
                    <BellOutlined />
                  </span>
                  <div>
                    <Tag>{type}</Tag>
                    <strong>{title}</strong>
                    <small>{copy}</small>
                  </div>
                </article>
              ))}
            </div>
          </Card>
        </Col>
        <Col xs={24} lg={9}>
          <Card className="surface-card" title="服务工单">
            <div className="ticket-empty">
              <CustomerServiceOutlined />
              <Title level={3}>服务台尚未接入</Title>
              <Text type="secondary">后续支持工单创建、优先级、SLA、沟通记录和附件审计。</Text>
            </div>
          </Card>
        </Col>
      </Row>
    </div>
  );
}

function ModuleHub({ config, children }: { config: HubConfig; children: ReactNode }) {
  return (
    <div className="page-stack page-reveal">
      <div className="page-heading">
        <div>
          <Text className="eyebrow">{config.eyebrow}</Text>
          <Title level={2}>{config.title}</Title>
          <Text type="secondary">{config.copy}</Text>
        </div>
        <Tag color="gold">{config.status}</Tag>
      </div>
      <Row gutter={[16, 16]}>
        {config.metrics.map((metric) => (
          <Col xs={24} md={8} key={metric.label}>
            <Card className="metric-card">
              {metric.icon}
              <Text>{metric.label}</Text>
              <strong>{metric.value}</strong>
              <small>{metric.note}</small>
            </Card>
          </Col>
        ))}
      </Row>
      <Row gutter={[16, 16]}>
        <Col xs={24} xl={15}>
          {children}
        </Col>
        <Col xs={24} xl={9}>
          <Card className="surface-card" title="能力路线">
            <Timeline
              items={config.lanes.map((lane) => ({
                color: 'gray',
                children: (
                  <div className="roadmap-item">
                    <Tag>{lane.state}</Tag>
                    <strong>{lane.title}</strong>
                    <Text type="secondary">{lane.copy}</Text>
                  </div>
                ),
              }))}
            />
          </Card>
        </Col>
      </Row>
    </div>
  );
}
function CasePreview() {
  return (
    <Card
      className="surface-card"
      title="案件队列设计"
      extra={<Segmented size="small" options={['全部', '待认领', '处理中']} />}
    >
      <div className="preview-table">
        <header>
          <span>案件 / 主体</span>
          <span>风险等级</span>
          <span>负责人</span>
          <span>SLA</span>
        </header>
        {['关联事实与命中策略', '人工调查结论', '处置动作与审计'].map((name, index) => (
          <div key={name}>
            <span>
              <FileSearchOutlined /> {name}
            </span>
            <Tag color={index === 0 ? 'red' : 'gold'}>待接入</Tag>
            <Text>—</Text>
            <Text>—</Text>
          </div>
        ))}
      </div>
    </Card>
  );
}
function AnalyticsPreview() {
  return (
    <Card className="surface-card analytics-canvas" title="指标模型设计">
      <div className="chart-placeholder">
        <AreaChartOutlined />
        <strong>租户级时间序列</strong>
        <Text type="secondary">决策事实 → 聚合指标 → 可筛选看板</Text>
        <div className="chart-bars">
          {[34, 62, 46, 78, 54, 89, 69, 95].map((height, i) => (
            <i key={i} style={{ height: `${height}%` }} />
          ))}
        </div>
      </div>
    </Card>
  );
}
function UsagePreview() {
  return (
    <Card className="surface-card" title="套餐与配额模型">
      <Space direction="vertical" size="large" style={{ width: '100%' }}>
        {[
          ['决策调用量', 0],
          ['峰值 QPS', 0],
          ['应用数量', 0],
        ].map(([label, value]) => (
          <div className="quota-row" key={String(label)}>
            <div>
              <strong>{label}</strong>
              <Text type="secondary">等待实时配额</Text>
            </div>
            <Progress percent={Number(value)} strokeColor="#e87931" />
          </div>
        ))}
      </Space>
    </Card>
  );
}
