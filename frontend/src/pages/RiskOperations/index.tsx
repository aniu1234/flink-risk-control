import {
  AlertOutlined,
  AuditOutlined,
  CheckCircleOutlined,
  ClockCircleOutlined,
  ExclamationCircleOutlined,
  FileSearchOutlined,
  PlusOutlined,
  TagsOutlined,
} from '@ant-design/icons';
import {
  Alert,
  Badge,
  Button,
  Card,
  Descriptions,
  Drawer,
  Empty,
  Form,
  Input,
  InputNumber,
  Modal,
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
import { useMemo, useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  addCaseRiskTag,
  addDecisionRiskTag,
  createDecisionDisposition,
  createManualFeedback,
  createRiskCase,
  getRiskCase,
  getRiskDecision,
  listRiskCases,
  listRiskDecisions,
  transitionRiskCase,
  type CaseFilters,
  type CreateCaseRequest,
  type CreateDispositionRequest,
  type CreateFeedbackRequest,
  type DecisionFilters,
  type DecisionView,
  type RiskCaseView,
  type TransitionCaseRequest,
} from '@/api/riskOperations';
import { controlQueryKeys } from '@/api/query';
import { useScope } from '@/app/ScopeContext';
import '@/styles/risk-operations.css';

const { Title, Text } = Typography;
type DecisionAction = 'case' | 'feedback' | 'disposition' | 'tag';
type CaseAction = 'transition' | 'tag';
type UnknownRow = Record<string, unknown>;

const riskColors: Record<string, string> = { LOW: 'green', MEDIUM: 'gold', HIGH: 'orange', CRITICAL: 'red' };
const caseColors: Record<string, string> = {
  OPEN: 'blue',
  ASSIGNED: 'cyan',
  IN_REVIEW: 'gold',
  SUSPENDED: 'orange',
  CLOSED: 'green',
};
const priorities = ['LOW', 'MEDIUM', 'HIGH', 'CRITICAL'];
const caseStatuses = ['OPEN', 'ASSIGNED', 'IN_REVIEW', 'SUSPENDED', 'CLOSED'];

export default function RiskOperations() {
  const { scope, ready } = useScope();
  const queryClient = useQueryClient();
  const [activeTab, setActiveTab] = useState('decisions');
  const [decisionFilters, setDecisionFilters] = useState<DecisionFilters>({ page: 1, pageSize: 20 });
  const [caseFilters, setCaseFilters] = useState<CaseFilters>({ page: 1, pageSize: 20 });
  const [selectedDecisionId, setSelectedDecisionId] = useState<string>();
  const [selectedCaseId, setSelectedCaseId] = useState<string>();
  const [decisionAction, setDecisionAction] = useState<DecisionAction>();
  const [caseAction, setCaseAction] = useState<CaseAction>();
  const [decisionForm] = Form.useForm<Record<string, unknown>>();
  const [caseForm] = Form.useForm<Record<string, unknown>>();

  const decisions = useQuery({
    queryKey: controlQueryKeys.riskDecisions(scope, decisionFilters),
    queryFn: ({ signal }) => listRiskDecisions(scope, decisionFilters, signal),
    enabled: ready,
  });
  const cases = useQuery({
    queryKey: controlQueryKeys.riskCases(scope, caseFilters),
    queryFn: ({ signal }) => listRiskCases(scope, caseFilters, signal),
    enabled: ready,
  });
  const decisionDetail = useQuery({
    queryKey: controlQueryKeys.riskDecision(scope, selectedDecisionId || ''),
    queryFn: ({ signal }) => getRiskDecision(scope, selectedDecisionId!, signal),
    enabled: ready && Boolean(selectedDecisionId),
  });
  const caseDetail = useQuery({
    queryKey: controlQueryKeys.riskCase(scope, selectedCaseId || ''),
    queryFn: ({ signal }) => getRiskCase(scope, selectedCaseId!, signal),
    enabled: ready && Boolean(selectedCaseId),
  });

  const refreshRiskOperations = async () => {
    await Promise.all([
      queryClient.invalidateQueries({ queryKey: [...controlQueryKeys.scope(scope), 'risk-decisions'] }),
      queryClient.invalidateQueries({ queryKey: [...controlQueryKeys.scope(scope), 'risk-cases'] }),
      selectedDecisionId
        ? queryClient.invalidateQueries({ queryKey: controlQueryKeys.riskDecision(scope, selectedDecisionId) })
        : Promise.resolve(),
      selectedCaseId
        ? queryClient.invalidateQueries({ queryKey: controlQueryKeys.riskCase(scope, selectedCaseId) })
        : Promise.resolve(),
    ]);
  };

  const decisionMutation = useMutation({
    mutationFn: async ({ action, values }: { action: DecisionAction; values: Record<string, unknown> }) => {
      if (!selectedDecisionId) throw new Error('请先选择决策');
      if (action === 'case') return createRiskCase(scope, selectedDecisionId, values as CreateCaseRequest);
      if (action === 'feedback')
        return createManualFeedback(scope, selectedDecisionId, values as CreateFeedbackRequest);
      if (action === 'disposition')
        return createDecisionDisposition(scope, selectedDecisionId, values as CreateDispositionRequest);
      return addDecisionRiskTag(scope, selectedDecisionId, String(values.tagName));
    },
    onSuccess: async (_, variables) => {
      await refreshRiskOperations();
      message.success(decisionActionLabel(variables.action, true));
      setDecisionAction(undefined);
      decisionForm.resetFields();
    },
  });

  const caseMutation = useMutation({
    mutationFn: async ({ action, values }: { action: CaseAction; values: Record<string, unknown> }) => {
      if (!selectedCaseId) throw new Error('请先选择案件');
      if (action === 'transition') return transitionRiskCase(scope, selectedCaseId, values as TransitionCaseRequest);
      return addCaseRiskTag(scope, selectedCaseId, String(values.tagName));
    },
    onSuccess: async (_, variables) => {
      await refreshRiskOperations();
      message.success(variables.action === 'transition' ? '案件状态已更新' : '案件标签已添加');
      setCaseAction(undefined);
      caseForm.resetFields();
    },
  });

  const criticalCount = useMemo(
    () =>
      (decisions.data?.items || []).filter((item) => item.riskLevel === 'HIGH' || item.riskLevel === 'CRITICAL').length,
    [decisions.data],
  );
  const reviewCount = useMemo(
    () => (cases.data?.items || []).filter((item) => item.status === 'OPEN' || item.status === 'IN_REVIEW').length,
    [cases.data],
  );

  const submitDecisionAction = async () => {
    if (!decisionAction) return;
    try {
      await decisionMutation.mutateAsync({ action: decisionAction, values: await decisionForm.validateFields() });
    } catch (error) {
      message.error(error instanceof Error ? error.message : '操作失败');
    }
  };
  const submitCaseAction = async () => {
    if (!caseAction) return;
    try {
      await caseMutation.mutateAsync({ action: caseAction, values: await caseForm.validateFields() });
    } catch (error) {
      message.error(error instanceof Error ? error.message : '操作失败');
    }
  };

  return (
    <div className="page-stack page-reveal risk-operations-page">
      <div className="risk-ops-hero">
        <div>
          <Text className="eyebrow">RISK OPERATIONS / LIVE QUEUE</Text>
          <Title level={2}>风险运营中心</Title>
          <Text>聚合决策事实、命中解释与人工审核，把建议动作闭环为可追踪的业务结果。</Text>
        </div>
        <div className="risk-ops-signal">
          <span>
            <AlertOutlined />
          </span>
          <div>
            <small>OPERATION SIGNAL</small>
            <strong>{criticalCount > 0 ? 'ATTENTION' : 'STABLE'}</strong>
          </div>
        </div>
      </div>
      {!ready && <Alert showIcon type="warning" message="绑定完整租户作用域后才能进入风险运营工作台" />}
      {(decisions.error || cases.error) && (
        <Alert
          showIcon
          type="error"
          message="风险运营数据加载失败"
          description={(decisions.error || (cases.error as Error))?.message}
        />
      )}
      <div className="risk-stat-grid">
        <Card>
          <Statistic title="决策事实" value={decisions.data?.total || 0} prefix={<FileSearchOutlined />} />
        </Card>
        <Card className="attention">
          <Statistic title="高风险（当前页）" value={criticalCount} prefix={<ExclamationCircleOutlined />} />
        </Card>
        <Card>
          <Statistic title="风险案件" value={cases.data?.total || 0} prefix={<AuditOutlined />} />
        </Card>
        <Card>
          <Statistic title="待审核（当前页）" value={reviewCount} prefix={<ClockCircleOutlined />} />
        </Card>
      </div>
      <Card className="risk-workbench-card">
        <Tabs
          activeKey={activeTab}
          onChange={setActiveTab}
          items={[
            {
              key: 'decisions',
              label: (
                <span>
                  <FileSearchOutlined /> 决策队列
                </span>
              ),
              children: (
                <DecisionQueue
                  data={decisions.data?.items || []}
                  loading={decisions.isFetching}
                  filters={decisionFilters}
                  total={decisions.data?.total || 0}
                  onFilters={setDecisionFilters}
                  onSelect={setSelectedDecisionId}
                />
              ),
            },
            {
              key: 'cases',
              label: (
                <span>
                  <AuditOutlined /> 案件工作台
                </span>
              ),
              children: (
                <CaseQueue
                  data={cases.data?.items || []}
                  loading={cases.isFetching}
                  filters={caseFilters}
                  total={cases.data?.total || 0}
                  onFilters={setCaseFilters}
                  onSelect={setSelectedCaseId}
                />
              ),
            },
          ]}
        />
      </Card>

      <Drawer
        title="决策调查视图"
        width={820}
        open={Boolean(selectedDecisionId)}
        onClose={() => setSelectedDecisionId(undefined)}
        className="risk-detail-drawer"
        extra={
          <Space wrap>
            <Button icon={<PlusOutlined />} onClick={() => setDecisionAction('case')}>
              创建案件
            </Button>
            <Button type="primary" icon={<CheckCircleOutlined />} onClick={() => setDecisionAction('feedback')}>
              人工反馈
            </Button>
          </Space>
        }
      >
        {decisionDetail.error && <Alert type="error" showIcon message={(decisionDetail.error as Error).message} />}
        {decisionDetail.data && (
          <DecisionDetail
            detail={decisionDetail.data}
            onAction={setDecisionAction}
            onCaseSelect={(caseId) => {
              setSelectedDecisionId(undefined);
              setSelectedCaseId(caseId);
              setActiveTab('cases');
            }}
          />
        )}
      </Drawer>
      <Drawer
        title="案件审核视图"
        width={780}
        open={Boolean(selectedCaseId)}
        onClose={() => setSelectedCaseId(undefined)}
        className="risk-detail-drawer"
        extra={
          <Space>
            <Button icon={<TagsOutlined />} onClick={() => setCaseAction('tag')}>
              添加标签
            </Button>
            <Button type="primary" icon={<AuditOutlined />} onClick={() => setCaseAction('transition')}>
              审核流转
            </Button>
          </Space>
        }
      >
        {caseDetail.error && <Alert type="error" showIcon message={(caseDetail.error as Error).message} />}
        {caseDetail.data && (
          <CaseDetail
            detail={caseDetail.data}
            onDecisionSelect={(decisionId) => {
              setSelectedCaseId(undefined);
              setSelectedDecisionId(decisionId);
              setActiveTab('decisions');
            }}
          />
        )}
      </Drawer>

      <Modal
        title={decisionAction ? decisionActionLabel(decisionAction, false) : ''}
        open={Boolean(decisionAction)}
        confirmLoading={decisionMutation.isPending}
        onCancel={() => {
          setDecisionAction(undefined);
          decisionForm.resetFields();
        }}
        onOk={submitDecisionAction}
        okText="确认提交"
        destroyOnHidden
      >
        <Form
          form={decisionForm}
          layout="vertical"
          preserve={false}
          initialValues={decisionActionInitialValues(decisionAction)}
        >
          {decisionAction && <DecisionActionFields action={decisionAction} />}
        </Form>
      </Modal>
      <Modal
        title={caseAction === 'transition' ? '审核并流转案件' : '添加案件标签'}
        open={Boolean(caseAction)}
        confirmLoading={caseMutation.isPending}
        onCancel={() => {
          setCaseAction(undefined);
          caseForm.resetFields();
        }}
        onOk={submitCaseAction}
        okText="确认提交"
        destroyOnHidden
      >
        <Form form={caseForm} layout="vertical" preserve={false}>
          {caseAction === 'transition' ? <TransitionFields /> : <TagField />}
        </Form>
      </Modal>
    </div>
  );
}

function DecisionQueue({
  data,
  loading,
  filters,
  total,
  onFilters,
  onSelect,
}: {
  data: DecisionView[];
  loading: boolean;
  filters: DecisionFilters;
  total: number;
  onFilters: (filters: DecisionFilters) => void;
  onSelect: (id: string) => void;
}) {
  return (
    <>
      <div className="risk-filter-bar">
        <Select
          allowClear
          placeholder="风险等级"
          value={filters.riskLevel}
          onChange={(riskLevel) => onFilters({ ...filters, riskLevel, page: 1 })}
          options={priorities.map((value) => ({ value }))}
        />
        <Select
          allowClear
          placeholder="最终动作"
          value={filters.finalAction}
          onChange={(finalAction) => onFilters({ ...filters, finalAction, page: 1 })}
          options={['PASS', 'REVIEW', 'VERIFY', 'REJECT', 'BLOCK'].map((value) => ({ value }))}
        />
        <Input.Search
          allowClear
          placeholder="主体哈希精确查询"
          value={filters.subjectIdHash}
          onChange={(event) => !event.target.value && onFilters({ ...filters, subjectIdHash: undefined, page: 1 })}
          onSearch={(subjectIdHash) => onFilters({ ...filters, subjectIdHash: subjectIdHash || undefined, page: 1 })}
        />
      </div>
      <Table<DecisionView>
        rowKey="decisionId"
        loading={loading}
        dataSource={data}
        onRow={(row) => ({ onClick: () => onSelect(row.decisionId), className: 'clickable-row' })}
        locale={{ emptyText: <Empty description="当前筛选范围内没有决策事实" /> }}
        pagination={{
          current: filters.page,
          pageSize: filters.pageSize,
          total,
          showSizeChanger: true,
          onChange: (page, pageSize) => onFilters({ ...filters, page, pageSize }),
        }}
        columns={[
          {
            title: '决策',
            dataIndex: 'decisionId',
            render: (value, row) => (
              <div>
                <strong>{row.finalAction}</strong>
                <div className="mono-caption">{value}</div>
              </div>
            ),
          },
          { title: '风险', dataIndex: 'riskLevel', render: (value) => <Tag color={riskColors[value]}>{value}</Tag> },
          { title: '评分', dataIndex: 'riskScore', render: (value) => <strong className="risk-score">{value}</strong> },
          {
            title: '主体',
            dataIndex: 'subjectIdHash',
            render: (value, row) => (
              <div>
                <span>{row.subjectType}</span>
                <div className="mono-caption">{value}</div>
              </div>
            ),
          },
          {
            title: '状态',
            dataIndex: 'decisionStatus',
            render: (value, row) => (
              <Space>
                <Badge status={row.fallback ? 'warning' : 'success'} />
                {value}
              </Space>
            ),
          },
          { title: '耗时', dataIndex: 'latencyMs', render: (value) => (value == null ? '-' : `${value} ms`) },
          { title: '决策时间', dataIndex: 'decidedAt', render: formatDate },
        ]}
      />
    </>
  );
}

function CaseQueue({
  data,
  loading,
  filters,
  total,
  onFilters,
  onSelect,
}: {
  data: RiskCaseView[];
  loading: boolean;
  filters: CaseFilters;
  total: number;
  onFilters: (filters: CaseFilters) => void;
  onSelect: (id: string) => void;
}) {
  return (
    <>
      <div className="risk-filter-bar">
        <Select
          allowClear
          placeholder="案件状态"
          value={filters.status}
          onChange={(status) => onFilters({ ...filters, status, page: 1 })}
          options={caseStatuses.map((value) => ({ value }))}
        />
        <Select
          allowClear
          placeholder="优先级"
          value={filters.priority}
          onChange={(priority) => onFilters({ ...filters, priority, page: 1 })}
          options={priorities.map((value) => ({ value }))}
        />
        <Input.Search
          allowClear
          placeholder="审核负责人"
          value={filters.assignedTo}
          onChange={(event) => !event.target.value && onFilters({ ...filters, assignedTo: undefined, page: 1 })}
          onSearch={(assignedTo) => onFilters({ ...filters, assignedTo: assignedTo || undefined, page: 1 })}
        />
      </div>
      <Table<RiskCaseView>
        rowKey="caseId"
        loading={loading}
        dataSource={data}
        onRow={(row) => ({ onClick: () => onSelect(row.caseId), className: 'clickable-row' })}
        locale={{ emptyText: <Empty description="当前筛选范围内没有风险案件" /> }}
        pagination={{
          current: filters.page,
          pageSize: filters.pageSize,
          total,
          showSizeChanger: true,
          onChange: (page, pageSize) => onFilters({ ...filters, page, pageSize }),
        }}
        columns={[
          {
            title: '案件',
            dataIndex: 'caseNo',
            render: (value, row) => (
              <div>
                <strong>{value}</strong>
                <div className="mono-caption">{row.caseType}</div>
              </div>
            ),
          },
          { title: '状态', dataIndex: 'status', render: (value) => <Tag color={caseColors[value]}>{value}</Tag> },
          { title: '优先级', dataIndex: 'priority', render: (value) => <Tag color={riskColors[value]}>{value}</Tag> },
          {
            title: '负责人',
            dataIndex: 'assignedTo',
            render: (value) => value || <Text type="secondary">未分配</Text>,
          },
          { title: '关联决策/命中', render: (_, row) => `${row.decisionCount} / ${row.hitRuleCount}` },
          {
            title: 'SLA',
            render: (_, row) => (row.slaBreach ? <Tag color="red">BREACHED</Tag> : formatDate(row.dueAt)),
          },
          { title: '更新时间', dataIndex: 'updatedAt', render: formatDate },
        ]}
      />
    </>
  );
}

function DecisionDetail({
  detail,
  onAction,
  onCaseSelect,
}: {
  detail: NonNullable<ReturnType<typeof useDecisionDetailType>>;
  onAction: (action: DecisionAction) => void;
  onCaseSelect: (caseId: string) => void;
}) {
  const decision = detail.decision;
  return (
    <div className="risk-detail-stack">
      <div className="decision-verdict">
        <div>
          <small>FINAL ACTION</small>
          <strong>{decision.finalAction}</strong>
        </div>
        <div className="score-dial">
          <span>{decision.riskScore}</span>
          <small>RISK SCORE</small>
        </div>
      </div>
      <Descriptions
        column={2}
        size="small"
        bordered
        items={[
          { key: 'id', label: '决策 ID', children: <code>{decision.decisionId}</code> },
          {
            key: 'level',
            label: '风险等级',
            children: <Tag color={riskColors[decision.riskLevel]}>{decision.riskLevel}</Tag>,
          },
          { key: 'subject', label: '主体', children: `${decision.subjectType} / ${decision.subjectIdHash}` },
          { key: 'status', label: '状态', children: decision.decisionStatus },
          { key: 'latency', label: '决策延迟', children: `${decision.latencyMs || 0} ms` },
          { key: 'time', label: '决策时间', children: formatDate(decision.decidedAt) },
        ]}
      />
      <section>
        <div className="detail-section-title">
          <div>
            <strong>规则命中解释</strong>
            <small>RULE HIT EXPLANATIONS</small>
          </div>
          <Badge count={detail.ruleHits.length} />
        </div>
        <Table<UnknownRow>
          size="small"
          pagination={false}
          rowKey={(row) => String(row.ruleHitId || row.hitId || row.ruleId || row.ruleCode)}
          dataSource={detail.ruleHits}
          locale={{ emptyText: '没有命中规则' }}
          columns={[
            {
              title: '规则',
              render: (_, row) => (
                <div>
                  <strong>{read(row, 'ruleName', 'ruleCode')}</strong>
                  <div className="mono-caption">{read(row, 'ruleId', 'ruleVersion')}</div>
                </div>
              ),
            },
            { title: '动作', render: (_, row) => <Tag>{read(row, 'action', 'hitAction')}</Tag> },
            { title: '分值', render: (_, row) => read(row, 'scoreContribution', 'score') },
            { title: '解释', render: (_, row) => read(row, 'explanation', 'reasonCode') },
          ]}
        />
      </section>
      <section>
        <div className="detail-section-title">
          <div>
            <strong>运营闭环</strong>
            <small>HUMAN FEEDBACK & DISPOSITION</small>
          </div>
          <Space>
            <Button size="small" onClick={() => onAction('tag')} icon={<TagsOutlined />}>
              标签
            </Button>
            <Button size="small" onClick={() => onAction('disposition')}>
              业务回传
            </Button>
          </Space>
        </div>
        <div className="closure-grid">
          <ClosureList title="人工反馈" rows={detail.feedback} primary="feedbackType" secondary="label" />
          <ClosureList
            title="业务处置"
            rows={detail.dispositions}
            primary="executedAction"
            secondary="executionStatus"
          />
        </div>
        <Space wrap>
          {detail.tags.map((tag) => (
            <Tag key={tag.tagId} color="volcano">
              {tag.tagName}
            </Tag>
          ))}
        </Space>
      </section>
      <section>
        <div className="detail-section-title">
          <div>
            <strong>关联案件</strong>
            <small>LINKED RISK CASES</small>
          </div>
          <Badge count={detail.cases.length} />
        </div>
        <Table<RiskCaseView>
          size="small"
          pagination={false}
          rowKey="caseId"
          dataSource={detail.cases}
          locale={{ emptyText: '该决策尚未进入案件流程' }}
          onRow={(row) => ({ onClick: () => onCaseSelect(row.caseId), className: 'clickable-row' })}
          columns={[
            {
              title: '案件编号',
              dataIndex: 'caseNo',
              render: (value, row) => (
                <div>
                  <strong>{value}</strong>
                  <div className="mono-caption">{row.caseType}</div>
                </div>
              ),
            },
            { title: '状态', dataIndex: 'status', render: (value) => <Tag color={caseColors[value]}>{value}</Tag> },
            { title: '优先级', dataIndex: 'priority', render: (value) => <Tag color={riskColors[value]}>{value}</Tag> },
            { title: '负责人', dataIndex: 'assignedTo', render: (value) => value || '未分配' },
          ]}
        />
      </section>
    </div>
  );
}

function CaseDetail({
  detail,
  onDecisionSelect,
}: {
  detail: import('@/api/riskOperations').RiskCaseDetailView;
  onDecisionSelect: (decisionId: string) => void;
}) {
  const riskCase = detail.riskCase;
  return (
    <div className="risk-detail-stack">
      <div className="case-banner">
        <div>
          <small>CASE NUMBER</small>
          <strong>{riskCase.caseNo}</strong>
        </div>
        <Tag color={caseColors[riskCase.status]}>{riskCase.status}</Tag>
      </div>
      <Descriptions
        column={2}
        size="small"
        bordered
        items={[
          {
            key: 'priority',
            label: '优先级',
            children: <Tag color={riskColors[riskCase.priority]}>{riskCase.priority}</Tag>,
          },
          { key: 'owner', label: '负责人', children: riskCase.assignedTo || '未分配' },
          { key: 'team', label: '团队', children: riskCase.ownerTeam || '-' },
          { key: 'due', label: '处理期限', children: formatDate(riskCase.dueAt) },
          { key: 'subject', label: '风险主体', children: `${riskCase.subjectType} / ${riskCase.subjectIdHash}` },
          { key: 'count', label: '关联决策', children: riskCase.decisionCount },
          { key: 'result', label: '最终结论', children: riskCase.finalDecision || '-' },
          { key: 'reason', label: '关闭原因', children: riskCase.closingReason || '-' },
        ]}
      />
      <section>
        <div className="detail-section-title">
          <div>
            <strong>关联决策</strong>
            <small>LINKED DECISIONS</small>
          </div>
        </div>
        <Space wrap>
          {(detail.decisionIds || []).map((id) => (
            <Button key={id} type="link" size="small" className="risk-linked-id" onClick={() => onDecisionSelect(id)}>
              {id}
            </Button>
          ))}
        </Space>
      </section>
      <section>
        <div className="detail-section-title">
          <div>
            <strong>审核轨迹</strong>
            <small>CASE TRANSITIONS</small>
          </div>
          <Badge count={(detail.transitions || []).length} />
        </div>
        <div className="transition-list">
          {(detail.transitions || []).map((row) => (
            <article key={String(row.transitionId)}>
              <span />
              <div>
                <strong>
                  {read(row, 'fromStatus')} → {read(row, 'toStatus')}
                </strong>
                <small>
                  {read(row, 'operatorId', 'createdBy')} · {formatDate(readRaw(row, 'createdAt'))}
                </small>
                <p>{read(row, 'reason')}</p>
              </div>
            </article>
          ))}
        </div>
      </section>
      <Space wrap>
        {(detail.tags || []).map((tag) => (
          <Tag key={tag.tagId} color="volcano">
            {tag.tagName}
          </Tag>
        ))}
      </Space>
    </div>
  );
}

function DecisionActionFields({ action }: { action: DecisionAction }) {
  if (action === 'case')
    return (
      <>
        <Form.Item name="caseType" label="案件类型" rules={[{ required: true }]}>
          <Input placeholder="例如：ACCOUNT_TAKEOVER" />
        </Form.Item>
        <Form.Item name="priority" label="优先级" rules={[{ required: true }]}>
          <Select options={priorities.map((value) => ({ value }))} />
        </Form.Item>
        <Form.Item name="assignedTo" label="负责人">
          <Input />
        </Form.Item>
        <Form.Item name="ownerTeam" label="处理团队">
          <Input />
        </Form.Item>
        <Form.Item name="reason" label="建案原因" rules={[{ required: true }]}>
          <Input.TextArea rows={3} />
        </Form.Item>
      </>
    );
  if (action === 'feedback')
    return (
      <>
        <Form.Item name="feedbackType" label="反馈类型" rules={[{ required: true }]}>
          <Select
            options={['CONFIRMED_FRAUD', 'FALSE_POSITIVE', 'USER_APPEAL', 'MANUAL_REVIEW'].map((value) => ({ value }))}
          />
        </Form.Item>
        <Form.Item name="label" label="人工标签">
          <Input />
        </Form.Item>
        <Form.Item name="confidence" label="置信度">
          <InputNumber min={0} max={100} addonAfter="%" />
        </Form.Item>
        <Form.Item name="labelSource" label="证据来源">
          <Input />
        </Form.Item>
        <Form.Item name="evidenceJson" label="证据摘要">
          <Input.TextArea rows={3} />
        </Form.Item>
      </>
    );
  if (action === 'disposition')
    return (
      <>
        <Form.Item name="idempotencyId" label="业务幂等号" rules={[{ required: true }]}>
          <Input />
        </Form.Item>
        <Form.Item name="sourceSystem" label="来源系统">
          <Input />
        </Form.Item>
        <Form.Item name="executedAction" label="实际执行动作" rules={[{ required: true }]}>
          <Input />
        </Form.Item>
        <Form.Item name="executionStatus" label="执行状态" rules={[{ required: true }]}>
          <Select options={['SUCCEEDED', 'FAILED', 'PARTIAL', 'PENDING'].map((value) => ({ value }))} />
        </Form.Item>
        <Form.Item name="businessResult" label="业务结果">
          <Input.TextArea rows={3} />
        </Form.Item>
      </>
    );
  return <TagField />;
}

function TransitionFields() {
  return (
    <>
      <Form.Item name="toStatus" label="目标状态" rules={[{ required: true }]}>
        <Segmented block options={caseStatuses} />
      </Form.Item>
      <Form.Item name="assignedTo" label="负责人">
        <Input />
      </Form.Item>
      <Form.Item name="finalDecision" label="最终结论">
        <Input placeholder="关闭案件时必填" />
      </Form.Item>
      <Form.Item name="reason" label="流转原因" rules={[{ required: true }]}>
        <Input.TextArea rows={3} />
      </Form.Item>
      <Form.Item name="evidenceJson" label="审核证据">
        <Input.TextArea rows={3} />
      </Form.Item>
    </>
  );
}

function TagField() {
  return (
    <Form.Item name="tagName" label="标签名称" rules={[{ required: true }, { max: 64 }]}>
      <Input prefix={<TagsOutlined />} placeholder="例如：重点账户" />
    </Form.Item>
  );
}

function ClosureList({
  title,
  rows,
  primary,
  secondary,
}: {
  title: string;
  rows: UnknownRow[];
  primary: string;
  secondary: string;
}) {
  return (
    <div>
      <small>{title}</small>
      {rows.length === 0 ? (
        <Text type="secondary">暂无记录</Text>
      ) : (
        rows.slice(0, 4).map((row, index) => (
          <article key={String(row.feedbackId || row.dispositionId || index)}>
            <strong>{read(row, primary)}</strong>
            <span>{read(row, secondary)}</span>
          </article>
        ))
      )}
    </div>
  );
}

function useDecisionDetailType() {
  return {} as import('@/api/riskOperations').DecisionDetailView;
}
function read(row: UnknownRow, ...keys: string[]) {
  return String(readRaw(row, ...keys) ?? '-');
}
function readRaw(row: UnknownRow, ...keys: string[]) {
  for (const key of keys) if (row[key] !== undefined && row[key] !== null) return row[key];
  return undefined;
}
function formatDate(value: unknown) {
  return typeof value === 'string' && value ? value.slice(0, 19).replace('T', ' ') : '-';
}
function decisionActionLabel(action: DecisionAction, completed: boolean) {
  const labels = {
    case: ['创建风险案件', '风险案件已创建'],
    feedback: ['提交人工反馈', '人工反馈已记录'],
    disposition: ['回传业务处置', '业务处置已记录'],
    tag: ['添加决策标签', '决策标签已添加'],
  } as const;
  return labels[action][completed ? 1 : 0];
}
function decisionActionInitialValues(action?: DecisionAction) {
  if (action === 'case') return { priority: 'HIGH' };
  if (action === 'feedback') return { feedbackType: 'MANUAL_REVIEW', confidence: 100, labelSource: 'RISK_OPERATOR' };
  if (action === 'disposition') return { idempotencyId: crypto.randomUUID(), executionStatus: 'SUCCEEDED' };
  return {};
}
