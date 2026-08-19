import {
  AuditOutlined,
  DesktopOutlined,
  KeyOutlined,
  SafetyCertificateOutlined,
  TeamOutlined,
} from '@ant-design/icons';
import { Alert, Button, Card, Col, Popconfirm, Row, Statistic, Table, Tag, Typography, message } from 'antd';
import { useAuth } from '@/app/AuthContext';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { controlQueryKeys } from '@/api/query';
import { getAccountSessions, revokeAccountSession } from '@/api/identity';
const { Title, Text } = Typography;

export default function IdentityRbac() {
  const { session, access } = useAuth();
  const queryClient = useQueryClient();
  const sessions = useQuery({
    queryKey: controlQueryKeys.accountSessions(),
    queryFn: ({ signal }) => getAccountSessions(signal),
  });
  const revoke = useMutation({
    mutationFn: revokeAccountSession,
    onSuccess: async () => {
      await queryClient.invalidateQueries({ queryKey: controlQueryKeys.accountSessions() });
      message.success('设备会话已撤销');
    },
  });
  const rows = [
    ...(access?.allowedPermissions || []).map((code) => ({ code, effect: 'ALLOW' as const })),
    ...(access?.deniedPermissions || []).map((code) => ({ code, effect: 'DENY' as const })),
  ];
  return (
    <div className="page-stack page-reveal">
      <div className="page-heading">
        <div>
          <Text className="eyebrow">IDENTITY / EFFECTIVE POLICY</Text>
          <Title level={2}>成员与 RBAC</Title>
          <Text type="secondary">展示当前成员经过角色绑定和 DENY 优先计算后的最终权限。</Text>
        </div>
        <Tag color="green">LIVE POLICY</Tag>
      </div>
      <Row gutter={[16, 16]}>
        <Col xs={24} lg={9}>
          <Card className="identity-card">
            <div className="identity-seal">
              <TeamOutlined />
            </div>
            <Title level={3}>{session?.userId}</Title>
            <Text type="secondary">Member · {session?.memberId}</Text>
            <div className="identity-meta">
              <span>
                租户<strong>{session?.tenantId}</strong>
              </span>
              <span>
                会话用途<strong>CONSOLE</strong>
              </span>
              <span>
                身份提供方<strong>TRUSTED</strong>
              </span>
            </div>
          </Card>
        </Col>
        <Col xs={24} lg={15}>
          <Row gutter={[16, 16]}>
            <Col span={12}>
              <Card className="policy-stat">
                <Statistic title="允许权限" value={access?.allowedPermissions.length || 0} prefix={<KeyOutlined />} />
                <Text type="secondary">角色聚合后的 ALLOW</Text>
              </Card>
            </Col>
            <Col span={12}>
              <Card className="policy-stat danger">
                <Statistic
                  title="拒绝权限"
                  value={access?.deniedPermissions.length || 0}
                  prefix={<SafetyCertificateOutlined />}
                />
                <Text type="secondary">DENY 始终覆盖 ALLOW</Text>
              </Card>
            </Col>
            <Col span={24}>
              <Alert
                showIcon
                icon={<AuditOutlined />}
                type="info"
                message="成员与角色目录接口仍在建设"
                description="当前页只展示已实现的会话身份与有效权限；成员列表、邀请、角色编排将在租户级查询契约完成后开放。"
              />
            </Col>
          </Row>
        </Col>
      </Row>
      <Card className="table-card" title="当前作用域有效权限" extra={<Tag>{access?.scopeKey}</Tag>}>
        <Table
          rowKey={(row) => `${row.effect}-${row.code}`}
          pagination={false}
          dataSource={rows}
          columns={[
            { title: '权限代码', dataIndex: 'code', render: (value) => <code>{value}</code> },
            {
              title: '决策',
              dataIndex: 'effect',
              width: 140,
              render: (value) => <Tag color={value === 'ALLOW' ? 'green' : 'red'}>{value}</Tag>,
            },
            {
              title: '说明',
              render: (_, row) =>
                row.effect === 'ALLOW' ? '可访问对应服务器菜单或执行操作' : '显式拒绝，不受其他角色允许规则影响',
            },
          ]}
        />
      </Card>
      <Card
        className="table-card"
        title={
          <span>
            <DesktopOutlined /> 登录历史与设备
          </span>
        }
        extra={<Tag>{sessions.data?.filter((item) => item.active).length || 0} 个活动会话</Tag>}
      >
        {sessions.error && (
          <Alert showIcon type="error" message="会话记录加载失败" description={(sessions.error as Error).message} />
        )}
        <Table
          rowKey="sessionId"
          loading={sessions.isLoading}
          dataSource={sessions.data || []}
          pagination={{ pageSize: 8 }}
          columns={[
            {
              title: '设备',
              dataIndex: 'deviceName',
              render: (value, row) => (
                <div>
                  <strong>{value}</strong>
                  <br />
                  <Text type="secondary">设备 {row.deviceFingerprint || '-'}</Text>
                </div>
              ),
            },
            {
              title: '租户 / 用途',
              render: (_, row) => (
                <div>
                  <code>{row.tenantId || '-'}</code>
                  <br />
                  <Tag>{row.sessionPurpose}</Tag>
                </div>
              ),
            },
            { title: '登录时间', dataIndex: 'loginAt', render: (value) => formatSessionTime(value) },
            { title: '最近活跃', dataIndex: 'lastSeenAt', render: (value) => (value ? formatSessionTime(value) : '-') },
            {
              title: '状态',
              render: (_, row) =>
                row.current ? (
                  <Tag color="processing">当前会话</Tag>
                ) : (
                  <Tag color={row.active ? 'green' : 'default'}>{row.active ? '活动' : '已撤销'}</Tag>
                ),
            },
            {
              title: '操作',
              width: 120,
              render: (_, row) =>
                row.current || !row.active ? null : (
                  <Popconfirm
                    title="撤销此设备会话？"
                    description="该设备的 Access Token 和 Refresh Token 将立即失效。"
                    onConfirm={() => revoke.mutate(row.sessionId)}
                  >
                    <Button danger size="small" loading={revoke.isPending}>
                      撤销
                    </Button>
                  </Popconfirm>
                ),
            },
          ]}
        />
      </Card>
    </div>
  );
}

function formatSessionTime(value: string) {
  return new Date(value).toLocaleString('zh-CN', { hour12: false });
}
