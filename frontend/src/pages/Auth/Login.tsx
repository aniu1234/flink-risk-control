import { ArrowRightOutlined, LockOutlined, SafetyCertificateOutlined } from '@ant-design/icons';
import { Alert, Button, Form, Input, InputNumber, Typography, message } from 'antd';
import { Navigate, useLocation, useNavigate } from 'react-router-dom';
import { useAuth } from '@/app/AuthContext';
import type { LoginRequest } from '@/types/auth';
import './login.css';
import { AccountRecoveryAction } from './AccountRecoveryAction';

const { Title, Text } = Typography;

export default function LoginPage() {
  const { status, login } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [form] = Form.useForm<LoginRequest>();
  const redirect = new URLSearchParams(location.search).get('redirect') || '/console';

  if (status === 'authenticated' || status === 'switching') return <Navigate to={redirect} replace />;

  const submit = async (values: LoginRequest) => {
    try {
      await login(values);
      navigate(redirect, { replace: true });
    } catch (error) {
      message.error(error instanceof Error ? error.message : '身份交换失败');
    }
  };

  return (
    <main className="auth-page">
      <section className="auth-story">
        <div className="auth-brand">
          <SafetyCertificateOutlined />
          <span>RISKFLOW</span>
        </div>
        <div className="auth-manifesto">
          <Text>TRUSTED CONTROL PLANE</Text>
          <Title>
            每一次决策，
            <br />
            都从可信身份开始。
          </Title>
          <p>身份、租户、工作空间、应用与环境被绑定到同一短期会话。前端不接受自声明租户，也不会复用旧 Scope 缓存。</p>
        </div>
        <div className="auth-signal">
          <i />
          <span>SESSION EXCHANGE READY</span>
        </div>
      </section>
      <section className="auth-form-panel">
        <div className="auth-form-wrap">
          <Text className="auth-kicker">IDENTITY EXCHANGE / 01</Text>
          <Title level={2}>进入风险控制台</Title>
          <Text type="secondary">使用上游 IdP 已验证的身份断言换取 RiskFlow 短期会话。</Text>
          <Alert
            className="auth-note"
            type="info"
            showIcon
            message="当前阶段使用受信身份交换；正式环境由 OIDC 网关自动注入断言。"
          />
          <Form<LoginRequest>
            form={form}
            layout="vertical"
            onFinish={submit}
            initialValues={{
              memberId: import.meta.env.VITE_RISKFLOW_MEMBER_ID || '',
              workspaceId: import.meta.env.VITE_RISKFLOW_WORKSPACE_ID || '',
              appId: import.meta.env.VITE_RISKFLOW_APP_ID || '',
              environment: import.meta.env.VITE_RISKFLOW_ENVIRONMENT_ID || '',
              identityProvider: import.meta.env.VITE_RISKFLOW_IDENTITY_PROVIDER || 'oidc',
              providerSubject: import.meta.env.VITE_RISKFLOW_PROVIDER_SUBJECT || '',
              identityAssertion: import.meta.env.VITE_RISKFLOW_IDENTITY_ASSERTION || '',
              sessionPurpose: 'WEB',
              expiresInSeconds: 900,
            }}
          >
            <div className="auth-grid">
              <Form.Item label="成员 ID" name="memberId" rules={[{ required: true }]}>
                <Input placeholder="member_..." />
              </Form.Item>
              <Form.Item label="IdP Subject" name="providerSubject" rules={[{ required: true }]}>
                <Input placeholder="已验证身份主体" />
              </Form.Item>
              <Form.Item label="工作空间 ID" name="workspaceId" rules={[{ required: true }]}>
                <Input />
              </Form.Item>
              <Form.Item label="应用 ID" name="appId" rules={[{ required: true }]}>
                <Input />
              </Form.Item>
              <Form.Item label="环境 ID" name="environment" rules={[{ required: true }]}>
                <Input />
              </Form.Item>
              <Form.Item label="身份提供方" name="identityProvider" rules={[{ required: true }]}>
                <Input />
              </Form.Item>
            </div>
            <Form.Item label="受信身份断言" name="identityAssertion" rules={[{ required: true }]}>
              <Input.Password prefix={<LockOutlined />} autoComplete="current-password" placeholder="由接入网关签发" />
            </Form.Item>
            <Form.Item name="sessionPurpose" hidden>
              <Input />
            </Form.Item>
            <Form.Item name="expiresInSeconds" hidden>
              <InputNumber />
            </Form.Item>
            <Button
              className="auth-submit"
              htmlType="submit"
              type="primary"
              size="large"
              loading={status === 'booting'}
            >
              建立可信会话 <ArrowRightOutlined />
            </Button>
          </Form>
          <AccountRecoveryAction />
        </div>
      </section>
    </main>
  );
}
