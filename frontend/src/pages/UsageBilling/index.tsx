import {
  AlertOutlined,
  ArrowRightOutlined,
  BarChartOutlined,
  CrownOutlined,
  DatabaseOutlined,
  PlusOutlined,
  ThunderboltOutlined,
} from '@ant-design/icons';
import {
  Alert,
  Button,
  Card,
  Col,
  Empty,
  Form,
  Input,
  InputNumber,
  Modal,
  Progress,
  Row,
  Select,
  Space,
  Table,
  Tabs,
  Tag,
  Typography,
  message,
} from 'antd';
import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  createPlanVersion,
  getTenantQuota,
  getUsageSummary,
  listEntitlementOverrides,
  listPlanVersions,
  upsertEntitlementOverride,
  type CreatePlanVersionRequest,
  type PlanVersionView,
  type TenantEntitlementOverrideView,
  type UpsertOverrideRequest,
  type UsageMetricView,
} from '@/api/billing';
import { controlQueryKeys } from '@/api/query';
import { useScope } from '@/app/ScopeContext';
import '@/styles/usage-billing.css';

const { Title, Text } = Typography;
const limitTypes = ['SOFT', 'HARD', 'THROTTLE', 'OBSERVE', 'UNLIMITED'];
const currentPeriod = () => new Date().toISOString().slice(0, 7);

export default function UsageBilling() {
  const { scope, ready } = useScope();
  const queryClient = useQueryClient();
  const [period, setPeriod] = useState(currentPeriod());
  const [planOpen, setPlanOpen] = useState(false);
  const [overrideOpen, setOverrideOpen] = useState(false);
  const [planForm] = Form.useForm<CreatePlanVersionRequest>();
  const [overrideForm] = Form.useForm<UpsertOverrideRequest>();
  const plans = useQuery({
    queryKey: controlQueryKeys.plans(),
    queryFn: ({ signal }) => listPlanVersions(signal),
    enabled: ready,
  });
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
  const overrides = useQuery({
    queryKey: controlQueryKeys.entitlementOverrides(scope.tenantId),
    queryFn: ({ signal }) => listEntitlementOverrides(scope.tenantId, signal),
    enabled: ready,
  });

  const createPlan = useMutation({
    mutationFn: createPlanVersion,
    onSuccess: async () => {
      await queryClient.invalidateQueries({ queryKey: controlQueryKeys.plans() });
      setPlanOpen(false);
      planForm.resetFields();
      message.success('套餐版本已创建');
    },
  });
  const createOverride = useMutation({
    mutationFn: (payload: UpsertOverrideRequest) => upsertEntitlementOverride(scope.tenantId, payload),
    onSuccess: async () => {
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: controlQueryKeys.entitlementOverrides(scope.tenantId) }),
        queryClient.invalidateQueries({ queryKey: controlQueryKeys.usageSummary(scope, period) }),
      ]);
      setOverrideOpen(false);
      overrideForm.resetFields();
      message.success('租户权益覆盖已生效，新发布将携带最新快照');
    },
  });

  const submitPlan = async () => {
    try {
      await createPlan.mutateAsync(await planForm.validateFields());
    } catch (error) {
      message.error(error instanceof Error ? error.message : '套餐创建失败');
    }
  };
  const submitOverride = async () => {
    try {
      await createOverride.mutateAsync(await overrideForm.validateFields());
    } catch (error) {
      message.error(error instanceof Error ? error.message : '权益覆盖失败');
    }
  };
  const failure = plans.error || quota.error || usage.error || overrides.error;

  return (
    <div className="page-stack page-reveal billing-page">
      <div className="billing-hero">
        <div>
          <Text className="eyebrow">ENTITLEMENTS / METERING</Text>
          <Title level={2}>用量与套餐</Title>
          <Text>以不可变账本核对实时配额，预测当前账期消耗并管理租户权益。</Text>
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
        <Space>
          <Button icon={<PlusOutlined />} onClick={() => setOverrideOpen(true)}>
            权益覆盖
          </Button>
          <Button type="primary" icon={<PlusOutlined />} onClick={() => setPlanOpen(true)}>
            新套餐版本
          </Button>
        </Space>
      </div>
      <div className="usage-grid">
        {(usage.data?.metrics || []).map((metric) => (
          <UsageCard key={metric.metricCode} metric={metric} />
        ))}
      </div>
      <Card className="billing-workbench">
        <Tabs
          items={[
            {
              key: 'plans',
              label: (
                <span>
                  <CrownOutlined /> 套餐版本
                </span>
              ),
              children: <PlanTable data={plans.data || []} loading={plans.isFetching} />,
            },
            {
              key: 'overrides',
              label: (
                <span>
                  <ThunderboltOutlined /> 租户覆盖权益
                </span>
              ),
              children: <OverrideTable data={overrides.data || []} loading={overrides.isFetching} />,
            },
            {
              key: 'policy',
              label: (
                <span>
                  <AlertOutlined /> 运行策略
                </span>
              ),
              children: <PolicyPanel quota={quota.data} />,
            },
          ]}
        />
      </Card>

      <Modal
        title="创建不可变套餐版本"
        open={planOpen}
        confirmLoading={createPlan.isPending}
        onCancel={() => setPlanOpen(false)}
        onOk={submitPlan}
        okText="创建版本"
        width={700}
      >
        <Form
          form={planForm}
          layout="vertical"
          className="billing-form-grid"
          initialValues={{ billingCycle: 'MONTHLY', currency: 'CNY', limitType: 'HARD', maxQps: 100 }}
        >
          <Form.Item name="planCode" label="套餐编码" rules={[{ required: true }]}>
            <Input placeholder="professional" />
          </Form.Item>
          <Form.Item name="planName" label="套餐名称" rules={[{ required: true }]}>
            <Input placeholder="专业版" />
          </Form.Item>
          <Form.Item name="planVersion" label="版本" rules={[{ required: true }]}>
            <Input placeholder="v1" />
          </Form.Item>
          <Form.Item name="billingCycle" label="计费周期">
            <Select options={['TRIAL', 'MONTHLY', 'QUARTERLY', 'YEARLY'].map((value) => ({ value }))} />
          </Form.Item>
          <Form.Item name="baseFee" label="基础费用">
            <InputNumber min={0} precision={2} addonAfter="CNY" />
          </Form.Item>
          <Form.Item name="limitType" label="超额策略">
            <Select options={limitTypes.map((value) => ({ value }))} />
          </Form.Item>
          <Form.Item name="includedDecisions" label="月决策量">
            <InputNumber min={0} />
          </Form.Item>
          <Form.Item name="includedEvents" label="月事件量">
            <InputNumber min={0} />
          </Form.Item>
          <Form.Item name="maxQps" label="峰值 QPS">
            <InputNumber min={1} />
          </Form.Item>
          <Form.Item name="versionReason" label="版本原因" className="span-all" rules={[{ required: true }]}>
            <Input.TextArea rows={3} />
          </Form.Item>
        </Form>
      </Modal>
      <Modal
        title="创建租户权益覆盖"
        open={overrideOpen}
        confirmLoading={createOverride.isPending}
        onCancel={() => setOverrideOpen(false)}
        onOk={submitOverride}
        okText="应用覆盖"
      >
        <Form
          form={overrideForm}
          layout="vertical"
          initialValues={{
            entitlementCode: 'quota.decision.sync.monthly',
            scopeType: 'ENVIRONMENT',
            limitType: 'HARD',
            workspaceId: scope.workspaceId,
            appId: scope.appId,
            environmentId: scope.environmentId,
          }}
        >
          <Form.Item name="entitlementCode" label="权益项" rules={[{ required: true }]}>
            <Select
              options={[
                { value: 'quota.decision.sync.monthly', label: '同步决策月配额' },
                { value: 'quota.event.ingested.monthly', label: '事件接收月配额' },
              ]}
            />
          </Form.Item>
          <Form.Item name="scopeType" label="覆盖范围">
            <Select options={['TENANT', 'WORKSPACE', 'APP', 'ENVIRONMENT'].map((value) => ({ value }))} />
          </Form.Item>
          <Form.Item name="limitType" label="超额策略">
            <Select options={limitTypes.map((value) => ({ value }))} />
          </Form.Item>
          <Form.Item name="workspaceId" hidden>
            <Input />
          </Form.Item>
          <Form.Item name="appId" hidden>
            <Input />
          </Form.Item>
          <Form.Item name="environmentId" hidden>
            <Input />
          </Form.Item>
          <Row gutter={12}>
            <Col span={12}>
              <Form.Item name="softLimit" label="软阈值">
                <InputNumber min={0} />
              </Form.Item>
            </Col>
            <Col span={12}>
              <Form.Item name="hardLimit" label="硬额度" rules={[{ required: true }]}>
                <InputNumber min={0} />
              </Form.Item>
            </Col>
          </Row>
          <Form.Item name="changeReason" label="变更原因" rules={[{ required: true }]}>
            <Input.TextArea rows={3} />
          </Form.Item>
        </Form>
      </Modal>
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

function PlanTable({ data, loading }: { data: PlanVersionView[]; loading: boolean }) {
  return (
    <Table<PlanVersionView>
      rowKey="planVersionId"
      loading={loading}
      dataSource={data}
      pagination={false}
      locale={{ emptyText: <Empty description="尚未配置套餐版本" /> }}
      columns={[
        {
          title: '套餐',
          render: (_, row) => (
            <div>
              <strong>{row.planName}</strong>
              <div className="mono-caption">
                {row.planCode} / {row.planVersion}
              </div>
            </div>
          ),
        },
        { title: '周期', dataIndex: 'billingCycle', render: (value) => <Tag>{value}</Tag> },
        { title: '决策额度', dataIndex: 'includedDecisions', render: amount },
        { title: '事件额度', dataIndex: 'includedEvents', render: amount },
        { title: 'QPS', dataIndex: 'maxQps' },
        {
          title: '策略',
          dataIndex: 'limitType',
          render: (value) => <Tag color={value === 'HARD' ? 'red' : 'gold'}>{value}</Tag>,
        },
        { title: '状态', dataIndex: 'status', render: (value) => <Tag color="green">{value}</Tag> },
      ]}
    />
  );
}

function OverrideTable({ data, loading }: { data: TenantEntitlementOverrideView[]; loading: boolean }) {
  return (
    <Table<TenantEntitlementOverrideView>
      rowKey="tenantEntitlementId"
      loading={loading}
      dataSource={data}
      pagination={false}
      locale={{ emptyText: <Empty description="当前租户没有自定义权益覆盖" /> }}
      columns={[
        {
          title: '权益',
          render: (_, row) => (
            <div>
              <strong>{row.entitlementCode}</strong>
              <div className="mono-caption">{row.metricCode}</div>
            </div>
          ),
        },
        { title: '范围', dataIndex: 'scopeType', render: (value) => <Tag>{value}</Tag> },
        { title: '策略', dataIndex: 'limitType', render: (value) => <Tag color="orange">{value}</Tag> },
        { title: '软/硬额度', render: (_, row) => `${amount(row.softLimit)} / ${amount(row.hardLimit)}` },
        { title: '原因', dataIndex: 'changeReason' },
        {
          title: '状态',
          dataIndex: 'status',
          render: (value) => <Tag color={value === 'ACTIVE' ? 'green' : 'default'}>{value}</Tag>,
        },
      ]}
    />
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
function amount(value: unknown) {
  return typeof value === 'number' ? value.toLocaleString() : value == null ? '∞' : String(value);
}
