import { CloudUploadOutlined, EyeOutlined, PlusOutlined, RollbackOutlined } from '@ant-design/icons';
import {
  Alert,
  Button,
  Card,
  Descriptions,
  Drawer,
  Form,
  Input,
  InputNumber,
  Modal,
  Select,
  Space,
  Steps,
  Table,
  Tag,
  Typography,
  message,
} from 'antd';
import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  createRelease,
  deployRelease,
  listReleases,
  listRuleSets,
  listRuntimeAcks,
  rollbackRelease,
  validateRelease,
} from '@/api/control';
import { controlQueryKeys } from '@/api/query';
import { useScope } from '@/app/ScopeContext';
import { useAuth } from '@/app/AuthContext';
import type { ReleaseView, RuntimeAckView } from '@/types/control';
const { Title, Text } = Typography;
const colors: Record<string, string> = {
  DRAFT: 'default',
  APPROVED: 'blue',
  DEPLOYING: 'gold',
  ACTIVE: 'green',
  FAILED: 'red',
  ROLLED_BACK: 'purple',
};

export default function Releases() {
  const { scope, ready } = useScope();
  const { access } = useAuth();
  const can = (permission: string) => access?.allowedPermissions.includes(permission) ?? false;
  const queryClient = useQueryClient();
  const [open, setOpen] = useState(false);
  const [detailId, setDetailId] = useState('');
  const [form] = Form.useForm();
  const releasesQuery = useQuery({
    queryKey: controlQueryKeys.releases(scope),
    queryFn: ({ signal }) => listReleases(scope, signal),
    enabled: ready,
    refetchInterval: (query) => (query.state.data?.some((item) => item.releaseStatus === 'DEPLOYING') ? 3000 : false),
  });
  const ruleSetsQuery = useQuery({
    queryKey: controlQueryKeys.ruleSets(scope),
    queryFn: ({ signal }) => listRuleSets(scope, signal),
    enabled: ready,
  });
  const rows = releasesQuery.data || [];
  const detail = rows.find((release) => release.releaseId === detailId);
  const acksQuery = useQuery({
    queryKey: controlQueryKeys.runtimeAcks(scope, detailId || 'none'),
    queryFn: ({ signal }) => listRuntimeAcks(scope, detailId, signal),
    enabled: ready && !!detailId,
    refetchInterval: detail?.releaseStatus === 'DEPLOYING' ? 3000 : false,
  });
  const refreshReleases = () => queryClient.invalidateQueries({ queryKey: controlQueryKeys.releases(scope) });
  const createMutation = useMutation({
    mutationFn: (payload: Record<string, unknown>) => createRelease(scope, payload),
    onSuccess: refreshReleases,
  });
  const validateMutation = useMutation({
    mutationFn: (id: string) => validateRelease(scope, id),
    onSuccess: refreshReleases,
  });
  const deployMutation = useMutation({
    mutationFn: (id: string) => deployRelease(scope, id),
    onSuccess: refreshReleases,
  });
  const rollbackMutation = useMutation({
    mutationFn: (id: string) => rollbackRelease(scope, id),
    onSuccess: refreshReleases,
  });
  const run = async (label: string, action: () => Promise<ReleaseView>) => {
    try {
      await action();
      message.success(`${label}已提交`);
    } catch (e) {
      message.error((e as Error).message);
    }
  };
  const submit = async () => {
    try {
      await createMutation.mutateAsync(await form.validateFields());
      message.success('发布单已创建');
      setOpen(false);
      form.resetFields();
    } catch (e) {
      message.error((e as Error).message);
    }
  };
  const step =
    detail?.releaseStatus === 'ACTIVE'
      ? 3
      : detail?.releaseStatus === 'DEPLOYING'
        ? 2
        : detail?.releaseStatus === 'APPROVED'
          ? 1
          : 0;
  return (
    <div className="page-stack page-reveal">
      <div className="page-heading">
        <div>
          <Text className="eyebrow">RELEASE CONTROL</Text>
          <Title level={2}>发布中心</Title>
          <Text type="secondary">编译不可变快照，并观察运行时 READY / ACTIVE 双阶段回执。</Text>
        </div>
        <Button
          type="primary"
          icon={<PlusOutlined />}
          disabled={!ready || !can('release.write')}
          onClick={() => setOpen(true)}
        >
          新建发布
        </Button>
      </div>
      {!ready && <Alert showIcon type="warning" message="填写完整作用域后才能管理发布" />}
      {releasesQuery.error && (
        <Alert showIcon type="error" message="发布列表加载失败" description={(releasesQuery.error as Error).message} />
      )}
      <Card className="table-card">
        <Table<ReleaseView>
          rowKey="releaseId"
          loading={releasesQuery.isFetching}
          dataSource={rows}
          pagination={false}
          scroll={{ x: 980 }}
          columns={[
            {
              title: '发布单',
              dataIndex: 'releaseNo',
              render: (value, row) => (
                <div>
                  <strong>{value}</strong>
                  <div className="mono-caption">{row.releaseId}</div>
                </div>
              ),
            },
            { title: '类型', dataIndex: 'releaseType' },
            { title: '状态', dataIndex: 'releaseStatus', render: (value) => <Tag color={colors[value]}>{value}</Tag> },
            {
              title: '目标快照',
              dataIndex: 'targetRuntimeSnapshotId',
              render: (value) => <span className="mono-caption">{value || '待编译'}</span>,
            },
            {
              title: '更新时间',
              dataIndex: 'updatedAt',
              render: (value: string) => value?.slice(0, 16).replace('T', ' '),
            },
            {
              title: '操作',
              fixed: 'right',
              render: (_, row) => (
                <Space>
                  <Button size="small" icon={<EyeOutlined />} onClick={() => setDetailId(row.releaseId)}>
                    详情
                  </Button>
                  {row.releaseStatus === 'DRAFT' && can('release.validate') && (
                    <Button
                      size="small"
                      loading={validateMutation.isPending}
                      onClick={() => run('校验', () => validateMutation.mutateAsync(row.releaseId))}
                    >
                      校验编译
                    </Button>
                  )}
                  {row.releaseStatus === 'APPROVED' && can('release.deploy') && (
                    <Button
                      type="primary"
                      size="small"
                      icon={<CloudUploadOutlined />}
                      loading={deployMutation.isPending}
                      onClick={() => run('部署', () => deployMutation.mutateAsync(row.releaseId))}
                    >
                      部署
                    </Button>
                  )}
                  {can('release.rollback') &&
                    ['ACTIVE', 'FAILED'].includes(row.releaseStatus) &&
                    row.sourceRuntimeSnapshotId && (
                      <Button
                        danger
                        size="small"
                        icon={<RollbackOutlined />}
                        loading={rollbackMutation.isPending}
                        onClick={() => run('回滚', () => rollbackMutation.mutateAsync(row.releaseId))}
                      >
                        回滚
                      </Button>
                    )}
                </Space>
              ),
            },
          ]}
        />
      </Card>
      <Modal
        title="创建发布单"
        open={open}
        confirmLoading={createMutation.isPending}
        onCancel={() => setOpen(false)}
        onOk={submit}
        okText="创建草稿"
      >
        <Form
          form={form}
          layout="vertical"
          initialValues={{
            releaseType: 'FULL',
            expectedRuntimeCount: 1,
            ackTimeoutSeconds: 60,
            maxDeploymentAttempts: 3,
            autoRollback: true,
          }}
        >
          <Form.Item name="ruleSetId" label="目标策略集" rules={[{ required: true }]}>
            <Select
              loading={ruleSetsQuery.isFetching}
              placeholder="选择策略集"
              options={(ruleSetsQuery.data || []).map((x) => ({
                value: x.ruleSetId,
                label: `${x.ruleSetName} · ${x.ruleSetCode}`,
              }))}
            />
          </Form.Item>
          <Form.Item name="releaseType" label="发布类型">
            <Select options={[{ value: 'FULL', label: '全量快照' }]} />
          </Form.Item>
          <Form.Item name="expectedRuntimeCount" label="预期运行时实例">
            <InputNumber min={1} max={100} style={{ width: '100%' }} />
          </Form.Item>
          <Space size="large" align="start">
            <Form.Item name="ackTimeoutSeconds" label="ACK 超时（秒）">
              <InputNumber min={10} max={3600} />
            </Form.Item>
            <Form.Item name="maxDeploymentAttempts" label="最大尝试次数">
              <InputNumber min={1} max={10} />
            </Form.Item>
            <Form.Item name="autoRollback" label="失败策略">
              <Select
                style={{ width: 150 }}
                options={[
                  { value: true, label: '自动回滚' },
                  { value: false, label: '转人工处理' },
                ]}
              />
            </Form.Item>
          </Space>
          <Form.Item name="releaseNote" label="发布说明">
            <Input.TextArea rows={3} />
          </Form.Item>
        </Form>
      </Modal>
      <Drawer
        title={detail ? `发布详情 · ${detail.releaseNo}` : '发布详情'}
        width={720}
        open={!!detailId}
        onClose={() => setDetailId('')}
      >
        <Steps
          current={step}
          status={detail?.releaseStatus === 'FAILED' ? 'error' : 'process'}
          items={['草稿', '校验通过', '运行时就绪', '活动版本'].map((title) => ({ title }))}
        />
        <Descriptions
          className="release-descriptions"
          column={2}
          bordered
          size="small"
          items={[
            {
              key: 'status',
              label: '状态',
              children: <Tag color={colors[detail?.releaseStatus || '']}>{detail?.releaseStatus}</Tag>,
            },
            {
              key: 'attempt',
              label: '部署阶段/尝试',
              children: detail?.deploymentStage
                ? `${detail.deploymentStage} · ${detail.deploymentAttemptCount}/${detail.maxDeploymentAttempts}`
                : '尚未部署',
            },
            {
              key: 'deadline',
              label: 'ACK 截止时间',
              children: detail?.ackDeadlineAt?.slice(0, 19).replace('T', ' ') || '—',
            },
            {
              key: 'rollback',
              label: '回滚发布单',
              children: <span className="mono-caption">{detail?.rollbackReleaseId || '—'}</span>,
            },
            {
              key: 'failure',
              label: '最近失败',
              span: 2,
              children: detail?.failureCode
                ? `${detail.failureCode}${detail.failureMessage ? ` · ${detail.failureMessage}` : ''}`
                : '—',
            },
            { key: 'type', label: '发布类型', children: detail?.releaseType },
            { key: 'release', label: '发布 ID', children: <span className="mono-caption">{detail?.releaseId}</span> },
            {
              key: 'snapshot',
              label: '目标快照',
              children: <span className="mono-caption">{detail?.targetRuntimeSnapshotId || '待生成'}</span>,
            },
          ]}
        />
        <Title level={4}>运行时实例回执</Title>
        <Table<RuntimeAckView>
          rowKey="ackId"
          loading={acksQuery.isFetching}
          size="small"
          pagination={false}
          dataSource={acksQuery.data || []}
          locale={{ emptyText: '尚未收到运行时 ACK' }}
          columns={[
            {
              title: '实例',
              dataIndex: 'instanceId',
              render: (value, row) => (
                <div>
                  <strong>{value}</strong>
                  <div className="mono-caption">{row.runtimeType}</div>
                </div>
              ),
            },
            { title: '阶段', dataIndex: 'stage', render: (value) => <Tag>{value}</Tag> },
            {
              title: '状态',
              dataIndex: 'status',
              render: (value) => <Tag color={value === 'FAILED' ? 'red' : 'green'}>{value}</Tag>,
            },
            { title: '版本', dataIndex: 'runtimeVersion' },
            {
              title: '时间',
              dataIndex: 'receivedAt',
              render: (value: string) => value?.slice(0, 19).replace('T', ' '),
            },
          ]}
        />
      </Drawer>
    </div>
  );
}
