import {
  ApartmentOutlined,
  AppstoreAddOutlined,
  AppstoreOutlined,
  CloudServerOutlined,
  CheckCircleOutlined,
  CloseCircleOutlined,
  CopyOutlined,
  LockOutlined,
  PauseCircleOutlined,
  PlayCircleOutlined,
  PlusOutlined,
  SafetyCertificateOutlined,
  StopOutlined,
  SyncOutlined,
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
  Row,
  Select,
  Progress,
  QRCode,
  Space,
  Spin,
  Tag,
  Typography,
  message,
} from 'antd';
import { useMemo, useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useAuth } from '@/app/AuthContext';
import { useScope } from '@/app/ScopeContext';
import { controlQueryKeys } from '@/api/query';
import {
  createApplication,
  createEnvironment,
  createTenantLifecycleTask,
  createWorkspace,
  getTenantLifecycleTasks,
  getTenantResourceTree,
  type ApplicationNode,
  type CreateApplicationRequest,
  type CreateEnvironmentRequest,
  type CreateTenantLifecycleRequest,
  type CreateWorkspaceRequest,
  type TenantLifecycleTaskView,
  type WorkspaceNode,
} from '@/api/tenantManagement';
import '@/styles/tenant-apps.css';
import { activateTotp, createStepUpGrant, enrollTotp, getMfaStatus, type TotpEnrollmentView } from '@/api/mfa';

const { Title, Text } = Typography;
type CreateKind = 'workspace' | 'application' | 'environment';
type LifecycleOperation = CreateTenantLifecycleRequest['operation'];
type FormValues = Record<string, string | number | boolean | undefined>;

export default function TenantApps() {
  const { access } = useAuth();
  const { scope, ready } = useScope();
  const can = (permission: string) => access?.allowedPermissions.includes(permission) ?? false;
  const queryClient = useQueryClient();
  const [createKind, setCreateKind] = useState<CreateKind>();
  const [lifecycleOperation, setLifecycleOperation] = useState<LifecycleOperation>();
  const [mfaOpen, setMfaOpen] = useState(false);
  const [enrollment, setEnrollment] = useState<TotpEnrollmentView>();
  const [form] = Form.useForm<FormValues>();
  const [lifecycleForm] = Form.useForm<{ reason: string; code: string }>();
  const [activationForm] = Form.useForm<{ code: string }>();
  const tree = useQuery({
    queryKey: controlQueryKeys.tenantResources(scope.tenantId),
    queryFn: ({ signal }) => getTenantResourceTree(scope.tenantId, signal),
    enabled: ready && can('tenant.read'),
  });
  const workspaces = tree.data?.workspaces || [];
  const applications = useMemo(() => workspaces.flatMap((item) => item.applications), [workspaces]);
  const environments = useMemo(() => applications.flatMap((item) => item.environments), [applications]);
  const lifecycle = useQuery({
    queryKey: controlQueryKeys.tenantLifecycleTasks(scope.tenantId),
    queryFn: ({ signal }) => getTenantLifecycleTasks(scope.tenantId, signal),
    enabled: ready && can('tenant.read'),
    refetchInterval: 3_000,
  });
  const mfaStatus = useQuery({
    queryKey: controlQueryKeys.mfaStatus(),
    queryFn: ({ signal }) => getMfaStatus(signal),
    enabled: ready,
  });
  const mutation = useMutation({
    mutationFn: async ({ kind, values }: { kind: CreateKind; values: FormValues }) => {
      if (kind === 'workspace') return createWorkspace(scope.tenantId, values as CreateWorkspaceRequest);
      const workspaceId = String(values.workspaceId);
      if (kind === 'application') {
        const payload = Object.fromEntries(Object.entries(values).filter(([key]) => key !== 'workspaceId'));
        return createApplication(scope.tenantId, workspaceId, payload as CreateApplicationRequest);
      }
      const appId = String(values.appId);
      const payload = Object.fromEntries(
        Object.entries(values).filter(([key]) => key !== 'workspaceId' && key !== 'appId'),
      );
      return createEnvironment(scope.tenantId, workspaceId, appId, payload as CreateEnvironmentRequest);
    },
    onSuccess: async (_, variables) => {
      await queryClient.invalidateQueries({ queryKey: controlQueryKeys.tenantResources(scope.tenantId) });
      message.success(`${kindLabel(variables.kind)}已创建`);
      setCreateKind(undefined);
      form.resetFields();
    },
  });
  const lifecycleMutation = useMutation({
    mutationFn: async ({
      operation,
      reason,
      code,
    }: {
      operation: LifecycleOperation;
      reason: string;
      code: string;
    }) => {
      const grant = await createStepUpGrant({ action: 'TENANT_LIFECYCLE', code });
      return createTenantLifecycleTask(scope.tenantId, { operation, reason }, grant.token);
    },
    onSuccess: async (_, variables) => {
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: controlQueryKeys.tenantLifecycleTasks(scope.tenantId) }),
        queryClient.invalidateQueries({ queryKey: controlQueryKeys.tenantResources(scope.tenantId) }),
      ]);
      message.success(`${operationLabel(variables.operation)}任务已提交`);
      setLifecycleOperation(undefined);
      lifecycleForm.resetFields();
    },
  });
  const enrollmentMutation = useMutation({
    mutationFn: () => enrollTotp(),
    onSuccess: (result) => setEnrollment(result),
  });
  const activationMutation = useMutation({
    mutationFn: ({ factorId, code }: { factorId: string; code: string }) => activateTotp(factorId, code),
    onSuccess: async () => {
      await queryClient.invalidateQueries({ queryKey: controlQueryKeys.mfaStatus() });
      message.success('TOTP MFA 已启用');
      setEnrollment(undefined);
      setMfaOpen(false);
      activationForm.resetFields();
    },
  });

  const openCreate = (kind: CreateKind, initial?: FormValues) => {
    setCreateKind(kind);
    form.setFieldsValue({ ...defaults(kind), ...initial });
  };
  const submit = async () => {
    if (!createKind) return;
    try {
      await mutation.mutateAsync({ kind: createKind, values: await form.validateFields() });
    } catch (error) {
      message.error(error instanceof Error ? error.message : '创建失败');
    }
  };
  const submitLifecycle = async () => {
    if (!lifecycleOperation) return;
    try {
      const values = await lifecycleForm.validateFields();
      await lifecycleMutation.mutateAsync({
        operation: lifecycleOperation,
        reason: values.reason.trim(),
        code: values.code,
      });
    } catch (error) {
      if (error instanceof Error) message.error(error.message);
    }
  };
  const startEnrollment = async () => {
    try {
      await enrollmentMutation.mutateAsync();
    } catch (error) {
      message.error(error instanceof Error ? error.message : 'MFA 登记失败');
    }
  };
  const activateEnrollment = async () => {
    if (!enrollment) return;
    try {
      const values = await activationForm.validateFields();
      await activationMutation.mutateAsync({ factorId: enrollment.factorId, code: values.code });
    } catch (error) {
      if (error instanceof Error) message.error(error.message);
    }
  };
  const openLifecycle = (operation: LifecycleOperation) => {
    setLifecycleOperation(operation);
    lifecycleForm.resetFields();
  };
  const tenantStatus = tree.data?.tenant.status || 'LOADING';
  const activeLifecycleTask = lifecycle.data?.find((task) => task.status === 'IN_PROGRESS');

  if (!can('tenant.read'))
    return (
      <Card className="empty-state">
        <SafetyCertificateOutlined />
        <Title level={3}>需要 tenant.read 权限</Title>
        <Text type="secondary">资源拓扑仅对当前租户授权成员开放。</Text>
      </Card>
    );

  return (
    <div className="page-stack page-reveal tenant-console-page">
      <div className="tenant-console-hero">
        <div>
          <Text className="eyebrow">ORGANIZATION / RESOURCE CONTROL</Text>
          <Title level={2}>租户与应用管理</Title>
          <Text>管理工作空间、应用与运行环境，所有资源均来自服务端可信租户树。</Text>
        </div>
        <Space wrap>
          <Tag color={statusColor(tenantStatus)}>{tenantStatus}</Tag>
          <Button icon={<LockOutlined />} onClick={() => setMfaOpen(true)}>
            {mfaStatus.data?.enabled ? 'MFA 已启用' : '设置 MFA'}
          </Button>
          <LifecycleActions
            status={tenantStatus}
            writable={can('tenant.write')}
            busy={Boolean(activeLifecycleTask)}
            onAction={openLifecycle}
          />
          <Button
            type="primary"
            icon={<PlusOutlined />}
            disabled={!can('tenant.write')}
            onClick={() => openCreate('workspace')}
          >
            新建工作空间
          </Button>
        </Space>
      </div>
      {tree.error && (
        <Alert
          showIcon
          type="error"
          message="租户资源加载失败"
          description={(tree.error as Error).message}
          action={
            <Button size="small" onClick={() => void tree.refetch()}>
              重试
            </Button>
          }
        />
      )}
      <Row gutter={[16, 16]}>
        <Col xs={24} md={8}>
          <Metric icon={<ApartmentOutlined />} label="工作空间" value={workspaces.length} note="租户内组织边界" />
        </Col>
        <Col xs={24} md={8}>
          <Metric
            icon={<AppstoreOutlined />}
            label="应用"
            value={applications.length}
            note={`${applications.filter((item) => item.application.status === 'ACTIVE').length} 个活动应用`}
          />
        </Col>
        <Col xs={24} md={8}>
          <Metric
            icon={<CloudServerOutlined />}
            label="环境"
            value={environments.length}
            note={`${environments.filter((item) => item.status === 'ONLINE').length} 个在线环境`}
          />
        </Col>
      </Row>
      <Spin spinning={tree.isFetching}>
        <div className="tenant-resource-stack">
          {workspaces.length === 0 && !tree.isFetching ? (
            <Card>
              <Empty description="当前租户还没有工作空间" />
            </Card>
          ) : (
            workspaces.map((node) => (
              <WorkspaceSection
                key={node.workspace.workspaceId}
                node={node}
                writable={can('tenant.write')}
                onCreate={openCreate}
              />
            ))
          )}
        </div>
      </Spin>
      <LifecycleSection
        tasks={lifecycle.data || []}
        loading={lifecycle.isFetching}
        error={lifecycle.error as Error | null}
        onRetry={() => void lifecycle.refetch()}
      />
      <Modal
        title={`新建${createKind ? kindLabel(createKind) : ''}`}
        open={Boolean(createKind)}
        confirmLoading={mutation.isPending}
        onCancel={() => {
          setCreateKind(undefined);
          form.resetFields();
        }}
        onOk={submit}
        okText="确认创建"
        destroyOnHidden
      >
        <Form form={form} layout="vertical" preserve={false}>
          {createKind && <CreateFields kind={createKind} workspaces={workspaces} applications={applications} />}
        </Form>
      </Modal>
      <Modal
        className="lifecycle-modal"
        title={lifecycleOperation ? operationLabel(lifecycleOperation) : '租户生命周期操作'}
        open={Boolean(lifecycleOperation)}
        confirmLoading={lifecycleMutation.isPending}
        onCancel={() => {
          setLifecycleOperation(undefined);
          lifecycleForm.resetFields();
        }}
        onOk={submitLifecycle}
        okText="提交生命周期任务"
        okButtonProps={{ danger: lifecycleOperation !== 'RESUME' }}
        destroyOnHidden
      >
        {lifecycleOperation && (
          <>
            <Alert
              showIcon
              type={lifecycleOperation === 'RESUME' ? 'info' : 'warning'}
              message={operationNotice(lifecycleOperation)}
              description="操作将通过 Temporal Saga 冻结或恢复环境与凭证，进度可在本页持续查看。"
            />
            <Form form={lifecycleForm} layout="vertical" className="lifecycle-reason-form">
              {!mfaStatus.data?.enabled && (
                <Alert
                  showIcon
                  type="warning"
                  message="提交前需要启用 TOTP MFA"
                  action={
                    <Button size="small" onClick={() => setMfaOpen(true)}>
                      立即设置
                    </Button>
                  }
                />
              )}
              <Form.Item
                name="reason"
                label="操作原因"
                rules={[
                  { required: true, message: '请填写操作原因' },
                  { min: 4, max: 255 },
                ]}
              >
                <Input.TextArea rows={4} showCount maxLength={255} placeholder="说明业务背景、影响范围或审批依据" />
              </Form.Item>
              <Form.Item
                name="code"
                label="身份验证器动态码"
                rules={[
                  { required: true, message: '请输入动态码' },
                  { pattern: /^\d{6}$/, message: '动态码必须为 6 位数字' },
                ]}
              >
                <Input
                  inputMode="numeric"
                  autoComplete="one-time-code"
                  maxLength={6}
                  prefix={<LockOutlined />}
                  placeholder="000000"
                />
              </Form.Item>
            </Form>
          </>
        )}
      </Modal>
      <Modal
        className="mfa-enrollment-modal"
        title="账户安全 · TOTP MFA"
        open={mfaOpen}
        onCancel={() => {
          setMfaOpen(false);
          setEnrollment(undefined);
          activationForm.resetFields();
        }}
        footer={null}
        destroyOnHidden
      >
        {mfaStatus.data?.enabled && !enrollment ? (
          <div className="mfa-enabled-state">
            <CheckCircleOutlined />
            <Title level={4}>MFA 已启用</Title>
            <Text type="secondary">{mfaStatus.data.factorName || 'Authenticator'} 已保护当前账户的高危操作。</Text>
          </div>
        ) : !enrollment ? (
          <div className="mfa-start-state">
            <Alert
              showIcon
              type="info"
              message="使用身份验证器保护高危操作"
              description="支持 Google Authenticator、Microsoft Authenticator、1Password 等标准 TOTP 应用。"
            />
            <Button
              type="primary"
              block
              icon={<LockOutlined />}
              loading={enrollmentMutation.isPending}
              onClick={startEnrollment}
            >
              生成 TOTP 密钥
            </Button>
          </div>
        ) : (
          <div className="mfa-enrollment-flow">
            <Alert
              showIcon
              type="warning"
              message="密钥仅展示一次"
              description="扫描二维码或手动保存密钥，然后输入身份验证器生成的 6 位动态码完成激活。"
            />
            <div className="mfa-qr">
              <QRCode value={enrollment.otpAuthUri} size={184} bordered={false} />
            </div>
            <div className="mfa-secret">
              <code>{enrollment.secret}</code>
              <Button
                type="text"
                icon={<CopyOutlined />}
                onClick={() =>
                  void navigator.clipboard.writeText(enrollment.secret).then(() => message.success('密钥已复制'))
                }
              >
                复制
              </Button>
            </div>
            <div className="mfa-recovery-panel">
              <div className="mfa-recovery-heading">
                <div>
                  <strong>离线恢复码</strong>
                  <Text type="secondary">每个恢复码只能使用一次，请存放在密码管理器中。</Text>
                </div>
                <Button
                  type="text"
                  icon={<CopyOutlined />}
                  onClick={() =>
                    void navigator.clipboard
                      .writeText(enrollment.recoveryCodes.join('\n'))
                      .then(() => message.success('恢复码已复制'))
                  }
                >
                  复制全部
                </Button>
              </div>
              <div className="mfa-recovery-grid">
                {enrollment.recoveryCodes.map((code) => (
                  <code key={code}>{code}</code>
                ))}
              </div>
            </div>
            <Form form={activationForm} layout="vertical">
              <Form.Item
                name="code"
                label="动态码"
                rules={[{ required: true }, { pattern: /^\d{6}$/, message: '请输入 6 位数字' }]}
              >
                <Input inputMode="numeric" autoComplete="one-time-code" maxLength={6} placeholder="000000" />
              </Form.Item>
            </Form>
            <Button type="primary" block loading={activationMutation.isPending} onClick={activateEnrollment}>
              验证并启用 MFA
            </Button>
          </div>
        )}
      </Modal>
    </div>
  );
}

function LifecycleActions({
  status,
  writable,
  busy,
  onAction,
}: {
  status: string;
  writable: boolean;
  busy: boolean;
  onAction: (operation: LifecycleOperation) => void;
}) {
  const disabled = !writable || busy;
  if (status === 'ACTIVE' || status === 'TRIAL')
    return (
      <>
        <Button icon={<PauseCircleOutlined />} disabled={disabled} onClick={() => onAction('PAUSE')}>
          暂停
        </Button>
        <Button danger icon={<StopOutlined />} disabled={disabled} onClick={() => onAction('SUSPEND')}>
          停用
        </Button>
      </>
    );
  if (status === 'PAUSED')
    return (
      <>
        <Button type="primary" icon={<PlayCircleOutlined />} disabled={disabled} onClick={() => onAction('RESUME')}>
          恢复
        </Button>
        <Button danger icon={<StopOutlined />} disabled={disabled} onClick={() => onAction('SUSPEND')}>
          停用
        </Button>
      </>
    );
  if (status === 'SUSPENDED' || status === 'RESTRICTED')
    return (
      <Button type="primary" icon={<PlayCircleOutlined />} disabled={disabled} onClick={() => onAction('RESUME')}>
        恢复租户
      </Button>
    );
  return null;
}

function LifecycleSection({
  tasks,
  loading,
  error,
  onRetry,
}: {
  tasks: TenantLifecycleTaskView[];
  loading: boolean;
  error: Error | null;
  onRetry: () => void;
}) {
  const latest = tasks[0];
  return (
    <Card className="tenant-lifecycle-card">
      <div className="lifecycle-card-heading">
        <div>
          <Text className="eyebrow">TENANT LIFECYCLE SAGA</Text>
          <Title level={3}>生命周期执行中心</Title>
          <Text type="secondary">环境、凭证与租户状态按同一任务边界执行，并保留可审计的补偿轨迹。</Text>
        </div>
        <Space>
          <SyncOutlined spin={loading} />
          <Text type="secondary">{latest ? `最近更新 ${formatTime(latest.updatedAt)}` : '暂无任务'}</Text>
        </Space>
      </div>
      {error && (
        <Alert
          showIcon
          type="error"
          message="生命周期任务加载失败"
          description={error.message}
          action={
            <Button size="small" onClick={onRetry}>
              重试
            </Button>
          }
        />
      )}
      {!latest && !loading && !error ? (
        <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description="尚未执行生命周期任务" />
      ) : (
        latest && (
          <>
            <div className="lifecycle-task-summary">
              <div>
                <span className={`lifecycle-operation-mark ${latest.operation.toLowerCase()}`}>
                  {operationIcon(latest.operation)}
                </span>
                <div>
                  <strong>{operationLabel(latest.operation)}</strong>
                  <small>
                    {latest.sourceStatus} → {latest.targetStatus}
                  </small>
                </div>
              </div>
              <Tag color={taskStatusColor(latest.status)}>{taskStatusLabel(latest.status)}</Tag>
              <div className="lifecycle-progress">
                <Progress
                  percent={Math.round(Number(latest.completionPercent))}
                  status={latest.status === 'FAILED' ? 'exception' : latest.status === 'DONE' ? 'success' : 'active'}
                  strokeColor="#d85d2a"
                />
                <small>当前步骤：{latest.currentStepCode}</small>
              </div>
            </div>
            {latest.failureReason && (
              <Alert showIcon type="error" message="执行失败" description={latest.failureReason} />
            )}
            <div className="lifecycle-step-track">
              {latest.steps.map((step) => (
                <div className={`lifecycle-step ${step.stepStatus.toLowerCase()}`} key={step.stepCode}>
                  <span>{stepIcon(step.stepStatus)}</span>
                  <div>
                    <strong>{step.stepName}</strong>
                    <small>{step.stepCode}</small>
                    {step.blockingReason && <em>{step.blockingReason}</em>}
                  </div>
                  <Tag>{stepStatusLabel(step.stepStatus)}</Tag>
                </div>
              ))}
            </div>
            {tasks.length > 1 && (
              <div className="lifecycle-history">
                <Text type="secondary">最近任务</Text>
                {tasks.slice(1, 5).map((task) => (
                  <div key={task.taskId}>
                    <span>{operationLabel(task.operation)}</span>
                    <code>{task.taskId.slice(-8)}</code>
                    <Tag color={taskStatusColor(task.status)}>{taskStatusLabel(task.status)}</Tag>
                    <time>{formatTime(task.createdAt)}</time>
                  </div>
                ))}
              </div>
            )}
          </>
        )
      )}
    </Card>
  );
}

function WorkspaceSection({
  node,
  writable,
  onCreate,
}: {
  node: WorkspaceNode;
  writable: boolean;
  onCreate: (kind: CreateKind, initial?: FormValues) => void;
}) {
  const workspace = node.workspace;
  return (
    <Card
      className="tenant-workspace-card"
      title={
        <div className="workspace-heading">
          <span>
            <ApartmentOutlined />
          </span>
          <div>
            <strong>{workspace.workspaceName}</strong>
            <small>
              {workspace.workspaceCode} · {workspace.defaultWorkspace ? '默认空间' : '独立空间'}
            </small>
          </div>
        </div>
      }
      extra={
        <Space>
          <Tag color={statusColor(workspace.status)}>{workspace.status}</Tag>
          <Button
            size="small"
            icon={<AppstoreAddOutlined />}
            disabled={!writable}
            onClick={() => onCreate('application', { workspaceId: workspace.workspaceId })}
          >
            新建应用
          </Button>
        </Space>
      }
    >
      <div className="tenant-application-grid">
        {node.applications.length === 0 ? (
          <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description="暂无应用" />
        ) : (
          node.applications.map((app) => (
            <ApplicationCard
              key={app.application.appId}
              node={app}
              workspaceId={workspace.workspaceId}
              writable={writable}
              onCreate={onCreate}
            />
          ))
        )}
      </div>
    </Card>
  );
}

function ApplicationCard({
  node,
  workspaceId,
  writable,
  onCreate,
}: {
  node: ApplicationNode;
  workspaceId: string;
  writable: boolean;
  onCreate: (kind: CreateKind, initial?: FormValues) => void;
}) {
  const app = node.application;
  return (
    <article className="tenant-application-card">
      <header>
        <div>
          <AppstoreOutlined />
          <strong>{app.appName}</strong>
        </div>
        <Tag color={statusColor(app.status)}>{app.status}</Tag>
      </header>
      <code>{app.appCode}</code>
      <div className="application-meta">
        <span>{app.appType}</span>
        <span>{app.timezone}</span>
      </div>
      <div className="environment-strip">
        {node.environments.map((env) => (
          <div key={env.environmentId}>
            <span className={`environment-dot ${env.status.toLowerCase()}`} />
            <div>
              <strong>{env.environment.toUpperCase()}</strong>
              <small>
                {env.status} · {env.decisionMode}
              </small>
            </div>
          </div>
        ))}
      </div>
      {node.environments.length === 0 && <Text type="secondary">尚未配置运行环境</Text>}
      <Button
        block
        size="small"
        icon={<CloudServerOutlined />}
        disabled={!writable}
        onClick={() => onCreate('environment', { workspaceId, appId: app.appId })}
      >
        添加环境
      </Button>
    </article>
  );
}

function CreateFields({
  kind,
  workspaces,
  applications,
}: {
  kind: CreateKind;
  workspaces: WorkspaceNode[];
  applications: ApplicationNode[];
}) {
  if (kind === 'workspace')
    return (
      <>
        <Form.Item
          name="workspaceCode"
          label="工作空间编码"
          rules={[{ required: true }, { pattern: /^[a-z0-9][a-z0-9_-]{2,63}$/ }]}
        >
          <Input />
        </Form.Item>
        <Form.Item name="workspaceName" label="名称" rules={[{ required: true }]}>
          <Input />
        </Form.Item>
        <Form.Item name="description" label="说明">
          <Input.TextArea rows={3} />
        </Form.Item>
        <Row gutter={12}>
          <Col span={12}>
            <Form.Item name="maxMembers" label="成员上限">
              <InputNumber min={1} className="field-full" />
            </Form.Item>
          </Col>
          <Col span={12}>
            <Form.Item name="maxApps" label="应用上限">
              <InputNumber min={1} className="field-full" />
            </Form.Item>
          </Col>
        </Row>
      </>
    );
  if (kind === 'application')
    return (
      <>
        <Form.Item name="workspaceId" label="工作空间" rules={[{ required: true }]}>
          <Select
            options={workspaces.map((item) => ({
              value: item.workspace.workspaceId,
              label: item.workspace.workspaceName,
            }))}
          />
        </Form.Item>
        <Form.Item
          name="appCode"
          label="应用编码"
          rules={[{ required: true }, { pattern: /^[a-z0-9][a-z0-9_-]{2,63}$/ }]}
        >
          <Input />
        </Form.Item>
        <Form.Item name="appName" label="应用名称" rules={[{ required: true }]}>
          <Input />
        </Form.Item>
        <Form.Item name="appType" label="应用类型">
          <Select options={['GENERAL', 'PAYMENT', 'ACCOUNT', 'MARKETING'].map((value) => ({ value }))} />
        </Form.Item>
        <Form.Item name="defaultSubjectType" label="默认主体">
          <Select allowClear options={['ACCOUNT', 'DEVICE', 'ORDER', 'TRANSACTION'].map((value) => ({ value }))} />
        </Form.Item>
      </>
    );
  return (
    <>
      <Form.Item name="workspaceId" label="工作空间" rules={[{ required: true }]}>
        <Select
          options={workspaces.map((item) => ({
            value: item.workspace.workspaceId,
            label: item.workspace.workspaceName,
          }))}
        />
      </Form.Item>
      <Form.Item noStyle shouldUpdate={(before, current) => before.workspaceId !== current.workspaceId}>
        {({ getFieldValue }) => (
          <Form.Item name="appId" label="应用" rules={[{ required: true }]}>
            <Select
              options={applications
                .filter((item) => item.application.workspaceId === getFieldValue('workspaceId'))
                .map((item) => ({ value: item.application.appId, label: item.application.appName }))}
            />
          </Form.Item>
        )}
      </Form.Item>
      <Form.Item
        name="environment"
        label="环境编码"
        rules={[{ required: true }, { pattern: /^[a-z0-9][a-z0-9_-]{1,31}$/ }]}
      >
        <Input placeholder="dev / staging / prod" />
      </Form.Item>
      <Form.Item name="decisionMode" label="决策模式">
        <Select options={['ONLINE', 'STREAMING', 'HYBRID'].map((value) => ({ value }))} />
      </Form.Item>
      <Form.Item name="failPolicy" label="故障策略">
        <Select options={['FAIL_OPEN', 'FAIL_CLOSED', 'STATIC_ACTION'].map((value) => ({ value }))} />
      </Form.Item>
      <Row gutter={12}>
        <Col span={12}>
          <Form.Item name="decisionTimeoutMs" label="超时（ms）">
            <InputNumber min={1} className="field-full" />
          </Form.Item>
        </Col>
        <Col span={12}>
          <Form.Item name="maxQps" label="最大 QPS">
            <InputNumber min={1} className="field-full" />
          </Form.Item>
        </Col>
      </Row>
    </>
  );
}

function Metric({ icon, label, value, note }: { icon: React.ReactNode; label: string; value: number; note: string }) {
  return (
    <Card className="metric-card">
      {icon}
      <Text>{label}</Text>
      <strong>{value}</strong>
      <small>{note}</small>
    </Card>
  );
}
function defaults(kind: CreateKind): FormValues {
  if (kind === 'workspace') return { maxMembers: 200, maxApps: 50 };
  if (kind === 'application') return { appType: 'GENERAL', timezone: 'Asia/Shanghai' };
  return {
    environment: 'dev',
    decisionMode: 'HYBRID',
    failPolicy: 'FAIL_CLOSED',
    staticFailAction: 'REVIEW',
    decisionTimeoutMs: 3000,
    maxQps: 10000,
    maxBurst: 20000,
  };
}
function kindLabel(kind: CreateKind) {
  return { workspace: '工作空间', application: '应用', environment: '环境' }[kind];
}
function statusColor(status: string) {
  return (
    (
      {
        ACTIVE: 'green',
        ONLINE: 'green',
        TRIAL: 'cyan',
        DRAFT: 'gold',
        PAUSED: 'gold',
        RESTRICTED: 'orange',
        OFFLINE: 'default',
        SUSPENDED: 'red',
        ARCHIVED: 'default',
      } as Record<string, string>
    )[status] || 'blue'
  );
}
function operationLabel(operation: LifecycleOperation) {
  return ({ PAUSE: '暂停租户', SUSPEND: '停用租户', RESUME: '恢复租户' } as const)[operation];
}
function operationNotice(operation: LifecycleOperation) {
  return (
    {
      PAUSE: '暂停后在线流量与凭证将暂时不可用',
      SUSPEND: '停用属于高风险操作，请确认影响范围',
      RESUME: '系统将按原快照恢复环境和有效凭证',
    } as const
  )[operation];
}
function operationIcon(operation: LifecycleOperation) {
  if (operation === 'RESUME') return <PlayCircleOutlined />;
  if (operation === 'PAUSE') return <PauseCircleOutlined />;
  return <StopOutlined />;
}
function taskStatusColor(status: string) {
  return (
    ({ DONE: 'green', FAILED: 'red', IN_PROGRESS: 'processing', CANCELLED: 'default' } as Record<string, string>)[
      status
    ] || 'blue'
  );
}
function taskStatusLabel(status: string) {
  return (
    ({ DONE: '已完成', FAILED: '失败', IN_PROGRESS: '执行中', CANCELLED: '已取消' } as Record<string, string>)[
      status
    ] || status
  );
}
function stepStatusLabel(status: string) {
  return (
    (
      { PENDING: '等待', RUNNING: '执行中', DONE: '完成', FAILED: '失败', COMPENSATED: '已补偿' } as Record<
        string,
        string
      >
    )[status] || status
  );
}
function stepIcon(status: string) {
  if (status === 'DONE') return <CheckCircleOutlined />;
  if (status === 'FAILED') return <CloseCircleOutlined />;
  if (status === 'RUNNING') return <SyncOutlined spin />;
  return <span className="step-pending-dot" />;
}
function formatTime(value: string) {
  return new Date(value).toLocaleString('zh-CN', { hour12: false });
}
