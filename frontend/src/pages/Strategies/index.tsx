import { PlusOutlined, SafetyCertificateOutlined } from '@ant-design/icons';
import { Alert, Button, Card, Empty, Form, Input, Modal, Select, Space, Table, Tag, Typography, message } from 'antd';
import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useNavigate } from 'react-router-dom';
import { createRuleSet, listRuleSets } from '@/api/control';
import { controlQueryKeys } from '@/api/query';
import { useScope } from '@/app/ScopeContext';
import type { RuleSetView } from '@/types/control';
const { Title, Text } = Typography;

export default function Strategies() {
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const { scope, ready } = useScope();
  const [open, setOpen] = useState(false);
  const [form] = Form.useForm();
  const ruleSets = useQuery({
    queryKey: controlQueryKeys.ruleSets(scope),
    queryFn: ({ signal }) => listRuleSets(scope, signal),
    enabled: ready,
  });
  const createMutation = useMutation({
    mutationKey: [...controlQueryKeys.ruleSets(scope), 'create'],
    mutationFn: (payload: Record<string, unknown>) => createRuleSet(scope, payload),
    onSuccess: async () => {
      await queryClient.invalidateQueries({ queryKey: controlQueryKeys.ruleSets(scope) });
      message.success('策略集已创建');
      setOpen(false);
      form.resetFields();
    },
  });
  const submit = async () => {
    try {
      await createMutation.mutateAsync(await form.validateFields());
    } catch (error) {
      message.error(error instanceof Error ? error.message : '策略集创建失败');
    }
  };
  return (
    <div className="page-stack page-reveal">
      <div className="page-heading">
        <div>
          <Text className="eyebrow">STRATEGY STUDIO</Text>
          <Title level={2}>策略中心</Title>
          <Text type="secondary">在当前环境中组织规则、版本与审批边界。</Text>
        </div>
        <Button type="primary" icon={<PlusOutlined />} disabled={!ready} onClick={() => setOpen(true)}>
          新建策略集
        </Button>
      </div>
      {!ready && <Alert showIcon type="warning" message="填写完整作用域后才能读取或创建策略" />}
      {ruleSets.error && (
        <Alert showIcon type="error" message="策略集加载失败" description={(ruleSets.error as Error).message} />
      )}
      <Card className="table-card">
        <Table<RuleSetView>
          rowKey="ruleSetId"
          loading={ruleSets.isFetching}
          dataSource={ruleSets.data || []}
          pagination={false}
          onRow={(row) => ({
            onClick: () => navigate(`/console/strategies/${row.ruleSetId}`),
            className: 'clickable-row',
          })}
          locale={{ emptyText: <Empty description="当前作用域还没有策略集" /> }}
          columns={[
            {
              title: '策略集',
              dataIndex: 'ruleSetName',
              render: (value, row) => (
                <Space>
                  <span className="table-icon">
                    <SafetyCertificateOutlined />
                  </span>
                  <div>
                    <strong>{value}</strong>
                    <div className="mono-caption">{row.ruleSetCode}</div>
                  </div>
                </Space>
              ),
            },
            { title: '场景', dataIndex: 'scenario', render: (value) => <Tag>{value}</Tag> },
            { title: '目标', dataIndex: 'purpose' },
            {
              title: '状态',
              dataIndex: 'status',
              render: (value) => <Tag color={value === 'ACTIVE' ? 'green' : 'gold'}>{value}</Tag>,
            },
            { title: '版本', render: (_, row) => `A${row.activeVersionNo || 0} / D${row.draftVersionNo || 0}` },
            {
              title: '创建时间',
              dataIndex: 'createdAt',
              render: (value: string) => value?.slice(0, 16).replace('T', ' '),
            },
          ]}
        />
      </Card>
      <Modal
        title="创建策略集"
        open={open}
        confirmLoading={createMutation.isPending}
        onCancel={() => setOpen(false)}
        onOk={submit}
        okText="创建"
      >
        <Form form={form} layout="vertical" initialValues={{ scenario: 'CUSTOM', purpose: 'RISK_SCORE' }}>
          <Form.Item name="ruleSetName" label="策略集名称" rules={[{ required: true }]}>
            <Input placeholder="例如：登录风险基线" />
          </Form.Item>
          <Form.Item name="ruleSetCode" label="策略集编码" rules={[{ required: true }]}>
            <Input placeholder="login_baseline" />
          </Form.Item>
          <Form.Item name="scenario" label="业务场景">
            <Select options={['LOGIN', 'OFFER', 'ORDER', 'ACTIVITY', 'CUSTOM'].map((value) => ({ value }))} />
          </Form.Item>
          <Form.Item name="purpose" label="决策目标">
            <Select options={['BLOCK', 'VERIFY', 'RISK_SCORE'].map((value) => ({ value }))} />
          </Form.Item>
        </Form>
      </Modal>
    </div>
  );
}
