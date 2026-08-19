import { CheckOutlined, CloseOutlined, PlusOutlined, RocketOutlined } from '@ant-design/icons';
import { useMutation, useQuery } from '@tanstack/react-query';
import {
  Alert,
  Button,
  Card,
  Empty,
  Form,
  Input,
  Modal,
  Progress,
  Space,
  Table,
  Tag,
  Timeline,
  Typography,
  message,
} from 'antd';
import { useState } from 'react';
import { createProductionOnboarding, decideProductionOnboarding, listProductionOnboardings } from '@/api/operations';
import { controlQueryKeys, queryClient } from '@/api/query';
import { useAuth } from '@/app/AuthContext';
import { useScope } from '@/app/ScopeContext';
import type { CreateProductionOnboardingRequest, ProductionOnboardingView } from '@/types/control';
const { Title, Text } = Typography;

export default function PlatformOps() {
  const { scope } = useScope();
  const { access } = useAuth();
  const [form] = Form.useForm<CreateProductionOnboardingRequest>();
  const [open, setOpen] = useState(false);
  const [selected, setSelected] = useState<ProductionOnboardingView>();
  const can = (permission: string) => access?.allowedPermissions.includes(permission) ?? false;
  const query = useQuery({
    queryKey: controlQueryKeys.productionOnboardings(scope.tenantId),
    queryFn: ({ signal }) => listProductionOnboardings(scope.tenantId, signal),
    enabled: can('tenant.read') && Boolean(scope.tenantId),
  });
  const refresh = () =>
    queryClient.invalidateQueries({ queryKey: controlQueryKeys.productionOnboardings(scope.tenantId) });
  const create = useMutation({
    mutationFn: (payload: CreateProductionOnboardingRequest) => createProductionOnboarding(scope.tenantId, payload),
    onSuccess: () => {
      setOpen(false);
      form.resetFields();
      void refresh();
      message.success('生产入驻任务已提交');
    },
    onError: showError,
  });
  const decide = useMutation({
    mutationFn: ({ task, action }: { task: ProductionOnboardingView; action: 'approve' | 'reject' }) =>
      decideProductionOnboarding(
        scope.tenantId,
        task.taskId,
        action,
        action === 'approve' ? '平台控制台审批通过' : '平台控制台退回',
      ),
    onSuccess: () => {
      void refresh();
      message.success('审批结果已提交');
    },
    onError: showError,
  });
  return (
    <div className="page-stack page-reveal">
      <div className="page-heading">
        <div>
          <Text className="eyebrow">PLATFORM OPERATIONS / TENANT SCOPED</Text>
          <Title level={2}>平台运营后台</Title>
          <Text type="secondary">当前实现生产入驻审批；跨租户运营总览仍按平台身份模型规划。</Text>
        </div>
        <Button type="primary" icon={<PlusOutlined />} disabled={!can('release.deploy')} onClick={() => setOpen(true)}>
          发起生产入驻
        </Button>
      </div>
      {!can('tenant.read') ? (
        <Card className="empty-state">
          <RocketOutlined />
          <Title level={3}>需要 tenant.read 权限</Title>
          <Text type="secondary">运营任务不会跨越当前会话绑定的租户边界。</Text>
        </Card>
      ) : (
        <>
          {query.error && (
            <Alert
              showIcon
              type="error"
              message="生产入驻任务加载失败"
              description={(query.error as Error).message}
              action={
                <Button size="small" onClick={() => void query.refetch()}>
                  重试
                </Button>
              }
            />
          )}
          <Card className="table-card" title="生产入驻任务" extra={<Tag color="green">IMPLEMENTED</Tag>}>
            <Table<ProductionOnboardingView>
              loading={query.isFetching}
              rowKey="taskId"
              dataSource={query.data || []}
              locale={{
                emptyText: <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description="当前租户暂无生产入驻任务" />,
              }}
              onRow={(row) => ({ onClick: () => setSelected(row) })}
              rowClassName="clickable-row"
              columns={[
                {
                  title: '任务',
                  render: (_, row) => (
                    <div>
                      <strong>{row.taskId}</strong>
                      <div className="mono-caption">APP · {row.relatedAppId}</div>
                    </div>
                  ),
                },
                {
                  title: '进度',
                  dataIndex: 'completionPercent',
                  render: (value) => <Progress percent={value} size="small" strokeColor="#e87931" />,
                },
                { title: '当前步骤', dataIndex: 'currentStepCode' },
                {
                  title: '状态',
                  dataIndex: 'status',
                  render: (value) => (
                    <Tag
                      color={value === 'DONE' ? 'green' : value === 'BLOCKED' || value === 'FAILED' ? 'red' : 'gold'}
                    >
                      {value}
                    </Tag>
                  ),
                },
                {
                  title: '审批',
                  render: (_, row) => (
                    <Space onClick={(event) => event.stopPropagation()}>
                      <Button
                        size="small"
                        icon={<CheckOutlined />}
                        disabled={!can('tenant.write') || row.status !== 'WAIT_REVIEW'}
                        onClick={() => decide.mutate({ task: row, action: 'approve' })}
                      >
                        通过
                      </Button>
                      <Button
                        size="small"
                        danger
                        icon={<CloseOutlined />}
                        disabled={!can('tenant.write') || row.status !== 'WAIT_REVIEW'}
                        onClick={() => decide.mutate({ task: row, action: 'reject' })}
                      >
                        退回
                      </Button>
                    </Space>
                  ),
                },
              ]}
            />
          </Card>
        </>
      )}
      <Modal
        title="发起生产入驻"
        open={open}
        onCancel={() => setOpen(false)}
        onOk={() => form.validateFields().then((value) => create.mutate(value))}
        confirmLoading={create.isPending}
      >
        <Form
          form={form}
          layout="vertical"
          initialValues={{
            workspaceId: scope.workspaceId,
            appId: scope.appId,
            environmentId: scope.environmentId,
            reason: '申请应用进入生产环境',
          }}
        >
          <Form.Item name="workspaceId" label="工作空间 ID" rules={[{ required: true }]}>
            <Input />
          </Form.Item>
          <Form.Item name="appId" label="应用 ID" rules={[{ required: true }]}>
            <Input />
          </Form.Item>
          <Form.Item name="environmentId" label="环境 ID" rules={[{ required: true }]}>
            <Input />
          </Form.Item>
          <Form.Item name="releaseId" label="已验证发布单 ID" rules={[{ required: true }]}>
            <Input />
          </Form.Item>
          <Form.Item name="reason" label="申请原因">
            <Input.TextArea rows={3} />
          </Form.Item>
        </Form>
      </Modal>
      <Modal
        title={`任务详情 · ${selected?.taskId || ''}`}
        open={Boolean(selected)}
        footer={null}
        onCancel={() => setSelected(undefined)}
      >
        <Progress percent={selected?.completionPercent || 0} strokeColor="#e87931" />
        <Timeline
          items={(selected?.steps || []).map((step) => ({
            color: step.stepStatus === 'DONE' ? 'green' : step.stepStatus === 'BLOCKED' ? 'red' : 'gray',
            children: (
              <div>
                <strong>{step.stepName}</strong>
                <div>
                  <Tag>{step.stepExecutor}</Tag>
                  <Tag>{step.stepStatus}</Tag>
                </div>
                <Text type="secondary">{step.blockingReason}</Text>
              </div>
            ),
          }))}
        />
      </Modal>
    </div>
  );
}
function showError(error: Error) {
  message.error(error.message);
}
