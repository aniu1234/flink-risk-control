import { CopyOutlined, KeyOutlined, PlusOutlined, ReloadOutlined, StopOutlined } from '@ant-design/icons';
import { useMutation, useQuery } from '@tanstack/react-query';
import {
  Alert,
  Button,
  Card,
  Empty,
  Form,
  Input,
  InputNumber,
  Modal,
  Popconfirm,
  Select,
  Space,
  Table,
  Tag,
  Typography,
  message,
} from 'antd';
import { useState } from 'react';
import { createCredential, listCredentials, revokeCredential, rotateCredential } from '@/api/operations';
import { controlQueryKeys, queryClient } from '@/api/query';
import { useAuth } from '@/app/AuthContext';
import { useScope } from '@/app/ScopeContext';
import type { CreateCredentialRequest, CredentialSecretView, CredentialView } from '@/types/control';
const { Title, Text, Paragraph } = Typography;

export default function Credentials() {
  const { scope, ready } = useScope();
  const { access } = useAuth();
  const [form] = Form.useForm<CreateCredentialRequest>();
  const [open, setOpen] = useState(false);
  const [secret, setSecret] = useState<CredentialSecretView | null>(null);
  const can = (permission: string) => access?.allowedPermissions.includes(permission) ?? false;
  const query = useQuery({
    queryKey: controlQueryKeys.credentials(scope),
    queryFn: ({ signal }) => listCredentials(scope, signal),
    enabled: ready && can('credential.read'),
  });
  const refresh = () => queryClient.invalidateQueries({ queryKey: controlQueryKeys.credentials(scope) });
  const create = useMutation({
    mutationFn: (value: CreateCredentialRequest) => createCredential(scope, value),
    onSuccess: (value) => {
      setOpen(false);
      form.resetFields();
      setSecret(value);
      void refresh();
    },
    onError: showError,
  });
  const rotate = useMutation({
    mutationFn: (item: CredentialView) => rotateCredential(scope, item.credentialId, '控制台例行轮换'),
    onSuccess: (value) => {
      setSecret(value);
      void refresh();
    },
    onError: showError,
  });
  const revoke = useMutation({
    mutationFn: (item: CredentialView) => revokeCredential(scope, item.credentialId, '控制台人工吊销'),
    onSuccess: () => {
      message.success('凭证已吊销');
      void refresh();
    },
    onError: showError,
  });

  return (
    <div className="page-stack page-reveal">
      <div className="page-heading">
        <div>
          <Text className="eyebrow">SECURITY / SECRET LIFECYCLE</Text>
          <Title level={2}>凭证管理</Title>
          <Text type="secondary">创建、轮换与吊销都绑定当前四级作用域，密钥明文只展示一次。</Text>
        </div>
        <Space>
          <Button icon={<ReloadOutlined />} onClick={() => void query.refetch()}>
            刷新
          </Button>
          <Button
            type="primary"
            icon={<PlusOutlined />}
            disabled={!can('credential.write')}
            onClick={() => setOpen(true)}
          >
            创建凭证
          </Button>
        </Space>
      </div>
      {!can('credential.read') ? (
        <Card className="empty-state">
          <KeyOutlined />
          <Title level={3}>当前成员没有 credential.read 权限</Title>
          <Text type="secondary">请由租户管理员授予最小必要权限，页面不会绕过服务端鉴权读取密钥元数据。</Text>
        </Card>
      ) : (
        <>
          {query.error && (
            <Alert
              showIcon
              type="error"
              message="凭证列表加载失败"
              description={(query.error as Error).message}
              action={
                <Button size="small" onClick={() => void query.refetch()}>
                  重试
                </Button>
              }
            />
          )}
          <Card className="table-card" title="作用域凭证" extra={<Tag color="green">SECRET SAFE</Tag>}>
            <Table<CredentialView>
              loading={query.isFetching}
              dataSource={query.data || []}
              rowKey="credentialId"
              scroll={{ x: 960 }}
              locale={{ emptyText: <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description="当前环境还没有凭证" /> }}
              columns={[
                {
                  title: '凭证',
                  render: (_, row) => (
                    <div>
                      <strong>{row.credentialName}</strong>
                      <div className="mono-caption">{row.keyId}</div>
                    </div>
                  ),
                },
                { title: '类型', dataIndex: 'credentialType', render: (value) => <Tag>{value}</Tag> },
                {
                  title: '权限范围',
                  dataIndex: 'scopes',
                  render: (values: string[]) => (
                    <Space wrap>
                      {values.map((value) => (
                        <Tag key={value}>{value}</Tag>
                      ))}
                    </Space>
                  ),
                },
                { title: '限流 / 分钟', dataIndex: 'rateLimitPerMinute' },
                { title: '版本', dataIndex: 'secretVersion' },
                {
                  title: '状态',
                  dataIndex: 'status',
                  render: (value) => (
                    <Tag color={value === 'ACTIVE' ? 'green' : value === 'REVOKED' ? 'red' : 'gold'}>{value}</Tag>
                  ),
                },
                {
                  title: '操作',
                  fixed: 'right',
                  width: 170,
                  render: (_, row) => (
                    <Space>
                      <Button
                        size="small"
                        disabled={!can('credential.rotate') || row.status === 'REVOKED'}
                        onClick={() => rotate.mutate(row)}
                      >
                        轮换
                      </Button>
                      <Popconfirm title="确认吊销该凭证？" onConfirm={() => revoke.mutate(row)}>
                        <Button
                          size="small"
                          danger
                          icon={<StopOutlined />}
                          disabled={!can('credential.revoke') || row.status === 'REVOKED'}
                        >
                          吊销
                        </Button>
                      </Popconfirm>
                    </Space>
                  ),
                },
              ]}
            />
          </Card>
        </>
      )}
      <Modal
        title="创建作用域凭证"
        open={open}
        onCancel={() => setOpen(false)}
        okText="创建并显示密钥"
        confirmLoading={create.isPending}
        onOk={() => form.validateFields().then((value) => create.mutate(value))}
      >
        <Form
          form={form}
          layout="vertical"
          initialValues={{
            credentialType: 'API_KEY',
            scopes: ['decision:execute'],
            rateLimitPerMinute: 6000,
            rateLimitPerHour: 100000,
            rotateIntervalDays: 90,
            reason: '应用首次接入',
          }}
        >
          <Form.Item name="credentialName" label="凭证名称" rules={[{ required: true }]}>
            <Input placeholder="生产决策服务" />
          </Form.Item>
          <Form.Item name="credentialType" label="类型" rules={[{ required: true }]}>
            <Select options={[{ value: 'API_KEY' }, { value: 'OAUTH_CLIENT' }]} />
          </Form.Item>
          <Form.Item name="scopes" label="权限范围">
            <Select
              mode="tags"
              options={[{ value: 'decision:execute' }, { value: 'event:write' }, { value: 'analytics:read' }]}
            />
          </Form.Item>
          <Space align="start" className="form-grid">
            <Form.Item name="rateLimitPerMinute" label="每分钟限流">
              <InputNumber min={1} />
            </Form.Item>
            <Form.Item name="rateLimitPerHour" label="每小时限流">
              <InputNumber min={1} />
            </Form.Item>
            <Form.Item name="rotateIntervalDays" label="轮换周期（天）">
              <InputNumber min={1} />
            </Form.Item>
          </Space>
          <Form.Item name="reason" label="创建原因" rules={[{ required: true }]}>
            <Input />
          </Form.Item>
        </Form>
      </Modal>
      <Modal
        title="请立即保存客户端密钥"
        open={Boolean(secret)}
        okText="我已安全保存"
        cancelButtonProps={{ style: { display: 'none' } }}
        onOk={() => setSecret(null)}
        closable={false}
        maskClosable={false}
      >
        <Paragraph type="warning">此密钥只展示一次。关闭后平台无法恢复，只能重新轮换。</Paragraph>
        <div className="secret-box">
          <code>{secret?.clientSecret}</code>
          <Button icon={<CopyOutlined />} onClick={() => copy(secret?.clientSecret || '')}>
            复制
          </Button>
        </div>
        <Text type="secondary">Key ID: {secret?.credential.keyId}</Text>
      </Modal>
    </div>
  );
}

function showError(error: Error) {
  message.error(error.message);
}
function copy(value: string) {
  void navigator.clipboard.writeText(value).then(() => message.success('已复制到剪贴板'));
}
