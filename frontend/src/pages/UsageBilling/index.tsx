import {
  AlertOutlined,
  ArrowRightOutlined,
  BarChartOutlined,
  CrownOutlined,
  DatabaseOutlined,
} from '@ant-design/icons';
import { Alert, Card, Empty, Input, Progress, Tag, Typography } from 'antd';
import { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { getTenantQuota, getUsageSummary, type UsageMetricView } from '@/api/billing';
import { controlQueryKeys } from '@/api/query';
import { useScope } from '@/app/ScopeContext';
import '@/styles/usage-billing.css';

const { Title, Text } = Typography;
const currentPeriod = () => new Date().toISOString().slice(0, 7);

export default function UsageBilling() {
  const { scope, ready } = useScope();
  const [period, setPeriod] = useState(currentPeriod());
  const quota = useQuery({
    queryKey: [...controlQueryKeys.scope(scope), 'effective-quota'],
    queryFn: ({ signal }) => getTenantQuota(scope, signal),
    enabled: ready,
  });
  const usage = useQuery({
    queryKey: controlQueryKeys.usageSummary(scope, period),
    queryFn: ({ signal }) => getUsageSummary(scope, period, signal),
    enabled: ready,
  });
  const failure = quota.error || usage.error;

  return (
    <div className="page-stack page-reveal billing-page">
      <div className="billing-hero">
        <div>
          <Text className="eyebrow">ENTITLEMENTS / METERING</Text>
          <Title level={2}>用量与套餐</Title>
          <Text>以不可变账本核对实时配额，预测当前账期消耗；套餐与权益变更由平台运营统一治理。</Text>
        </div>
        <div className="plan-seal">
          <CrownOutlined />
          <small>CURRENT PLAN</small>
          <strong>{usage.data?.planCode?.toUpperCase() || '—'}</strong>
          <Tag color="green">{usage.data?.subscriptionStatus || 'LOADING'}</Tag>
        </div>
      </div>
      {!ready && <Alert type="warning" showIcon message="绑定完整作用域后才能查看用量与配额" />}
      {failure && (
        <Alert type="error" showIcon message="用量与套餐数据加载失败" description={(failure as Error).message} />
      )}
      <div className="billing-toolbar">
        <div>
          <strong>账期视图</strong>
          <small>所有用量均来自只追加账本</small>
        </div>
        <Input type="month" value={period} onChange={(event) => setPeriod(event.target.value || currentPeriod())} />
      </div>
      <div className="usage-grid">
        {(usage.data?.metrics || []).map((metric) => (
          <UsageCard key={metric.metricCode} metric={metric} />
        ))}
      </div>
      <Card className="billing-workbench">
        <Alert
          type="info"
          showIcon
          icon={<AlertOutlined />}
          message="租户控制台仅展示用量与生效配额"
          description="全局套餐版本、租户权益覆盖和审批记录已迁移至平台运营权限域。"
        />
        <PolicyPanel quota={quota.data} />
      </Card>
    </div>
  );
}

function UsageCard({ metric }: { metric: UsageMetricView }) {
  const percent = Math.min(100, Math.max(0, metric.usageRatio));
  const danger = metric.usageRatio >= 100;
  const warning = metric.usageRatio >= 70;
  return (
    <Card className={`usage-card ${danger ? 'danger' : warning ? 'warning' : ''}`}>
      <div className="usage-card-head">
        <span>{metric.metricCode === 'event.ingested' ? <DatabaseOutlined /> : <BarChartOutlined />}</span>
        <div>
          <small>{metric.metricCode}</small>
          <strong>{metric.metricName}</strong>
        </div>
        <Tag>{metric.limitType}</Tag>
      </div>
      <div className="usage-numbers">
        <strong>{metric.used.toLocaleString()}</strong>
        <span>/ {metric.limit == null ? '∞' : metric.limit.toLocaleString()}</span>
      </div>
      <Progress percent={percent} showInfo={false} strokeColor={danger ? '#b8493d' : warning ? '#d89614' : '#66885f'} />
      <div className="usage-foot">
        <span>
          剩余 <b>{metric.remaining == null ? '无限制' : metric.remaining.toLocaleString()}</b>
        </span>
        <span>
          预测 <b>{metric.forecast.toLocaleString()}</b>
        </span>
        <span>
          占比 <b>{metric.usageRatio}%</b>
        </span>
      </div>
    </Card>
  );
}

function PolicyPanel({ quota }: { quota?: import('@/api/billing').TenantQuotaView }) {
  if (!quota) return <Empty description="正在加载运行策略" />;
  return (
    <div className="policy-panel">
      <div>
        <small>SUBSCRIPTION</small>
        <strong>
          {quota.planCode} / {quota.planVersion}
        </strong>
        <span>{quota.subscriptionStatus}</span>
      </div>
      <ArrowRightOutlined />
      <div>
        <small>QUOTA POLICY</small>
        <strong>{quota.limitType}</strong>
        <span>{quota.failOpen ? '存储异常时短时放行' : '存储异常时保守拒绝'}</span>
      </div>
      <ArrowRightOutlined />
      <div>
        <small>RUNTIME SNAPSHOT</small>
        <strong>V{quota.snapshotVersion || 0}</strong>
        <span>发布后进入在线执行路径</span>
      </div>
    </div>
  );
}
