import { KeyOutlined } from '@ant-design/icons';
import { Alert, Button, Form, Input, Modal, message } from 'antd';
import { useState } from 'react';

interface RecoveryValues {
  identifier: string;
  recoveryCode: string;
}

export function AccountRecoveryAction() {
  const [open, setOpen] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [form] = Form.useForm<RecoveryValues>();

  const submit = async () => {
    const values = await form.validateFields();
    setSubmitting(true);
    try {
      await fetch('/api/v1/auth/account-recovery', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json', 'X-Request-ID': crypto.randomUUID() },
        body: JSON.stringify({
          identifier: values.identifier.trim(),
          recoveryCode: values.recoveryCode.trim(),
        }),
      });
      message.success('恢复请求已受理。若信息有效，现有会话已撤销，请重新登录并绑定 MFA。');
      setOpen(false);
      form.resetFields();
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <>
      <Button className="auth-recovery-link" type="link" icon={<KeyOutlined />} onClick={() => setOpen(true)}>
        使用离线恢复码恢复账户
      </Button>
      <Modal
        title="账户安全恢复"
        open={open}
        footer={null}
        destroyOnHidden
        onCancel={() => {
          setOpen(false);
          form.resetFields();
        }}
      >
        <Alert
          className="auth-recovery-notice"
          type="warning"
          showIcon
          message="恢复后所有会话与 MFA 因子都会失效"
          description="主密码仍由企业身份源管理。完成恢复后，请重新登录并绑定新的身份验证器。"
        />
        <Form form={form} layout="vertical" onFinish={() => void submit()}>
          <Form.Item
            name="identifier"
            label="邮箱或手机号"
            rules={[{ required: true, message: '请输入账户邮箱或手机号' }, { max: 128 }]}
          >
            <Input autoComplete="username" placeholder="owner@example.com" />
          </Form.Item>
          <Form.Item
            name="recoveryCode"
            label="一次性恢复码"
            rules={[{ required: true, message: '请输入恢复码' }, { max: 64 }]}
          >
            <Input.Password autoComplete="one-time-code" placeholder="XXXX-XXXX-XXXX" />
          </Form.Item>
          <Button block type="primary" htmlType="submit" loading={submitting}>
            确认恢复并撤销会话
          </Button>
        </Form>
      </Modal>
    </>
  );
}
