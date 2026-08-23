import { ArrowLeftOutlined, CheckOutlined, CodeOutlined, ExperimentOutlined, PlusOutlined } from '@ant-design/icons';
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
  Row,
  Select,
  Spin,
  Tag,
  Timeline,
  Typography,
  message,
} from 'antd';
import { useEffect, useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useNavigate, useParams } from 'react-router-dom';
import {
  createRule,
  createRuleVersion,
  diagnoseRule,
  listRuleVersions,
  listRules,
  validateRuleVersion,
} from '@/api/control';
import { controlQueryKeys } from '@/api/query';
import { useScope } from '@/app/ScopeContext';
import type { RuleDiagnosticView, RuleVersionView, RuleView } from '@/types/control';
import '@/styles/diagnostics.css';
const { Title, Text } = Typography;
const SAMPLE = JSON.stringify(
  { event: { amount: 6800, type: 'PAYMENT' }, user: { accountAgeDays: 3, verified: false } },
  null,
  2,
);
const EMPTY_RULES: RuleView[] = [];

export default function StrategyDetail() {
  const navigate = useNavigate();
  const { ruleSetId = '' } = useParams();
  const { scope, ready } = useScope();
  const queryClient = useQueryClient();
  const [selectedId, setSelectedId] = useState('');
  const [ruleOpen, setRuleOpen] = useState(false);
  const [versionOpen, setVersionOpen] = useState(false);
  const [debouncedExpression, setDebouncedExpression] = useState('');
  const [ruleForm] = Form.useForm();
  const [versionForm] = Form.useForm();
  const expression = Form.useWatch('dslText', versionForm) || '';
  const sampleJson = Form.useWatch('sampleJson', versionForm);
  const rulesQuery = useQuery({
    queryKey: controlQueryKeys.rules(scope, ruleSetId),
    queryFn: ({ signal }) => listRules(scope, ruleSetId, signal),
    enabled: ready && !!ruleSetId,
  });
  const rules = rulesQuery.data || EMPTY_RULES;
  const selected = rules.find((rule) => rule.ruleId === selectedId) || rules[0];
  useEffect(() => {
    if (selected?.ruleId !== selectedId) setSelectedId(selected?.ruleId || '');
  }, [selected, selectedId]);
  const versionsQuery = useQuery({
    queryKey: controlQueryKeys.versions(scope, ruleSetId, selected?.ruleId || 'none'),
    queryFn: ({ signal }) => listRuleVersions(scope, ruleSetId, selected!.ruleId, signal),
    enabled: ready && !!selected,
  });
  useEffect(() => {
    if (!versionOpen || !ready || !expression.trim()) {
      setDebouncedExpression('');
      return;
    }
    const timer = window.setTimeout(() => setDebouncedExpression(expression.trim()), 450);
    return () => window.clearTimeout(timer);
  }, [expression, versionOpen, ready]);
  const diagnosticQuery = useQuery({
    queryKey: controlQueryKeys.diagnostic(scope, debouncedExpression),
    queryFn: ({ signal }) => diagnoseRule(scope, debouncedExpression, undefined, signal),
    enabled: versionOpen && ready && !!debouncedExpression,
    staleTime: 0,
  });
  const createRuleMutation = useMutation({
    mutationFn: (payload: Record<string, unknown>) => createRule(scope, ruleSetId, payload),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: controlQueryKeys.rules(scope, ruleSetId) }),
  });
  const createVersionMutation = useMutation({
    mutationFn: (payload: Record<string, unknown>) => createRuleVersion(scope, ruleSetId, selected!.ruleId, payload),
    onSuccess: () =>
      queryClient.invalidateQueries({ queryKey: controlQueryKeys.versions(scope, ruleSetId, selected!.ruleId) }),
  });
  const validateMutation = useMutation({
    mutationFn: (version: RuleVersionView) =>
      validateRuleVersion(scope, ruleSetId, selected!.ruleId, version.versionNo),
    onSuccess: () =>
      queryClient.invalidateQueries({ queryKey: controlQueryKeys.versions(scope, ruleSetId, selected!.ruleId) }),
  });
  const sampleMutation = useMutation<RuleDiagnosticView, Error, string | undefined>({
    mutationFn: (sample) => diagnoseRule(scope, expression.trim(), sample),
  });
  const diagnostic = sampleMutation.data || diagnosticQuery.data;
  const diagnosing = sampleMutation.isPending || diagnosticQuery.isFetching;
  const submitRule = async () => {
    try {
      await createRuleMutation.mutateAsync(await ruleForm.validateFields());
      message.success('规则已创建');
      setRuleOpen(false);
      ruleForm.resetFields();
    } catch (e) {
      message.error((e as Error).message);
    }
  };
  const submitVersion = async () => {
    if (!selected) return;
    try {
      const values = await versionForm.validateFields();
      const { sampleJson: ignored, ...payload } = values;
      void ignored;
      await createVersionMutation.mutateAsync(payload);
      message.success('草稿版本已保存');
      setVersionOpen(false);
      versionForm.resetFields();
    } catch (e) {
      message.error((e as Error).message);
    }
  };
  const validate = async (version: RuleVersionView) => {
    try {
      await validateMutation.mutateAsync(version);
      message.success(`V${version.versionNo} 校验通过`);
    } catch (e) {
      message.error((e as Error).message);
    }
  };
  const runSample = async () => {
    if (!expression.trim()) return;
    try {
      await sampleMutation.mutateAsync(sampleJson);
    } catch (e) {
      message.error((e as Error).message);
    }
  };
  return (
    <div className="page-stack page-reveal">
      <div className="page-heading">
        <div>
          <Button type="text" icon={<ArrowLeftOutlined />} onClick={() => navigate('/console/strategies')}>
            返回策略中心
          </Button>
          <Text className="eyebrow">RULESET / {ruleSetId}</Text>
          <Title level={2}>规则编排</Title>
        </div>
        <Button type="primary" icon={<PlusOutlined />} onClick={() => setRuleOpen(true)}>
          新建规则
        </Button>
      </div>
      {!ready && <Alert type="warning" showIcon message="当前作用域不完整" />}
      {rulesQuery.error && (
        <Alert type="error" showIcon message="规则加载失败" description={(rulesQuery.error as Error).message} />
      )}
      <Spin spinning={rulesQuery.isFetching}>
        <Row gutter={[16, 16]} className="strategy-workbench">
          <Col xs={24} lg={8}>
            <Card title={`规则清单 · ${rules.length}`} className="rule-list-card">
              {rules.length ? (
                rules.map((rule) => (
                  <button
                    key={rule.ruleId}
                    className={`rule-item ${selected?.ruleId === rule.ruleId ? 'active' : ''}`}
                    onClick={() => setSelectedId(rule.ruleId)}
                  >
                    <span>
                      <CodeOutlined />
                    </span>
                    <div>
                      <strong>{rule.ruleName}</strong>
                      <small>
                        {rule.ruleCode} · P{rule.priority}
                      </small>
                    </div>
                    <Tag color={rule.status === 'ACTIVE' ? 'green' : 'gold'}>{rule.status}</Tag>
                  </button>
                ))
              ) : (
                <Empty description="暂无规则" />
              )}
            </Card>
          </Col>
          <Col xs={24} lg={16}>
            <Card
              className="version-panel"
              loading={versionsQuery.isFetching}
              title={selected?.ruleName || '选择一条规则'}
              extra={
                <Button icon={<PlusOutlined />} disabled={!selected} onClick={() => setVersionOpen(true)}>
                  新建版本
                </Button>
              }
            >
              {selected ? (
                <>
                  <div className="rule-summary">
                    <div>
                      <small>规则类型</small>
                      <strong>{selected.ruleType}</strong>
                    </div>
                    <div>
                      <small>风险等级</small>
                      <strong>{selected.riskLevel}</strong>
                    </div>
                    <div>
                      <small>建议动作</small>
                      <strong>{selected.actionRecommendation}</strong>
                    </div>
                    <div>
                      <small>风险权重</small>
                      <strong>{selected.riskScoreWeight}</strong>
                    </div>
                  </div>
                  <Timeline
                    className="version-timeline"
                    items={(versionsQuery.data || []).map((version) => ({
                      color: version.status === 'APPROVED' ? 'green' : 'gray',
                      children: (
                        <div className="version-entry">
                          <div>
                            <Tag color={version.status === 'APPROVED' ? 'green' : 'gold'}>
                              V{version.versionNo} · {version.status}
                            </Tag>
                            <Text type="secondary">{version.createdAt?.slice(0, 16).replace('T', ' ')}</Text>
                          </div>
                          <pre>{version.dslText}</pre>
                          {version.status === 'DRAFT' && (
                            <Button
                              size="small"
                              icon={<CheckOutlined />}
                              loading={validateMutation.isPending}
                              onClick={() => validate(version)}
                            >
                              校验并批准
                            </Button>
                          )}
                          {version.compiledChecksum && (
                            <small className="mono-caption">SHA {version.compiledChecksum}</small>
                          )}
                        </div>
                      ),
                    }))}
                  />
                </>
              ) : (
                <Empty description="选择规则查看版本" />
              )}
            </Card>
          </Col>
        </Row>
      </Spin>
      <Modal
        title="创建规则"
        open={ruleOpen}
        confirmLoading={createRuleMutation.isPending}
        onCancel={() => setRuleOpen(false)}
        onOk={submitRule}
      >
        <Form
          form={ruleForm}
          layout="vertical"
          initialValues={{
            ruleCategory: 'STANDARD',
            ruleType: 'EXPRESSION',
            riskLevel: 'HIGH',
            actionRecommendation: 'REVIEW',
            priority: 100,
            riskScoreWeight: 10,
          }}
        >
          <Row gutter={12}>
            <Col span={12}>
              <Form.Item name="ruleName" label="规则名称" rules={[{ required: true }]}>
                <Input />
              </Form.Item>
            </Col>
            <Col span={12}>
              <Form.Item name="ruleCode" label="规则编码" rules={[{ required: true }]}>
                <Input />
              </Form.Item>
            </Col>
          </Row>
          <Row gutter={12}>
            <Col span={12}>
              <Form.Item name="ruleType" label="规则类型">
                <Select options={['EXPRESSION', 'THRESHOLD', 'CEP', 'LIST', 'MODEL'].map((value) => ({ value }))} />
              </Form.Item>
            </Col>
            <Col span={12}>
              <Form.Item name="riskLevel" label="风险等级" rules={[{ required: true }]}>
                <Select options={['LOW', 'MEDIUM', 'HIGH', 'CRITICAL'].map((value) => ({ value }))} />
              </Form.Item>
            </Col>
          </Row>
          <Row gutter={12}>
            <Col span={8}>
              <Form.Item name="actionRecommendation" label="建议动作">
                <Select
                  options={['ALLOW', 'WARN', 'VERIFY', 'REVIEW', 'LIMIT', 'DISABLE', 'BLOCK'].map((value) => ({
                    value,
                  }))}
                />
              </Form.Item>
            </Col>
            <Col span={8}>
              <Form.Item name="priority" label="优先级">
                <InputNumber min={1} max={999} />
              </Form.Item>
            </Col>
            <Col span={8}>
              <Form.Item name="riskScoreWeight" label="风险权重">
                <InputNumber min={1} max={100} />
              </Form.Item>
            </Col>
          </Row>
        </Form>
      </Modal>
      <Modal
        width={860}
        title={`新建规则版本 · ${selected?.ruleName || ''}`}
        open={versionOpen}
        confirmLoading={createVersionMutation.isPending}
        onCancel={() => setVersionOpen(false)}
        onOk={submitVersion}
        okText="保存草稿"
      >
        <Form form={versionForm} layout="vertical" initialValues={{ dslLanguage: 'AVIATOR', sampleJson: SAMPLE }}>
          <Form.Item name="dslLanguage" label="表达式语言">
            <Select options={[{ value: 'AVIATOR' }]} />
          </Form.Item>
          <Form.Item name="dslText" label="Aviator 表达式" rules={[{ required: true }]}>
            <Input.TextArea
              className="expression-editor"
              rows={8}
              placeholder="event.amount > 5000 && user.accountAgeDays < 7"
            />
          </Form.Item>
          <div className={`diagnostic-strip ${diagnostic?.valid ? 'valid' : diagnostic ? 'invalid' : ''}`}>
            <Spin size="small" spinning={diagnosing} />
            <div>
              <strong>
                {diagnosing
                  ? '正在编译'
                  : diagnostic?.valid
                    ? '表达式有效'
                    : diagnostic
                      ? '表达式需要修正'
                      : '输入表达式后自动诊断'}
              </strong>
              <small>
                {diagnostic?.errorMessage ||
                  (diagnostic?.durationMicros
                    ? `编译耗时 ${diagnostic.durationMicros} μs`
                    : '服务端使用与运行时相同的 Aviator 编译器')}
              </small>
            </div>
            {diagnostic?.matched !== null && diagnostic?.matched !== undefined && (
              <Tag color={diagnostic.matched ? 'green' : 'default'}>
                {diagnostic.matched ? '样本命中' : '样本未命中'}
              </Tag>
            )}
          </div>
          <Form.Item name="sampleJson" label="测试样本 JSON">
            <Input.TextArea className="sample-editor" rows={7} />
          </Form.Item>
          <Button icon={<ExperimentOutlined />} loading={diagnosing} onClick={runSample}>
            运行测试样本
          </Button>
          <Form.Item name="publishForApprovalReason" label="变更说明" style={{ marginTop: 18 }}>
            <Input placeholder="说明风险假设和变更原因" />
          </Form.Item>
        </Form>
      </Modal>
    </div>
  );
}
