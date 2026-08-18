import { CloudUploadOutlined, EyeOutlined, PlusOutlined } from '@ant-design/icons';
import { Alert, Button, Card, Descriptions, Drawer, Form, Input, InputNumber, Modal, Select, Space, Steps, Table, Tag, Typography, message } from 'antd';
import { useCallback, useEffect, useState } from 'react';
import { createRelease, deployRelease, listReleases, listRuleSets, listRuntimeAcks, validateRelease } from '@/api/control';
import { useScope } from '@/app/ScopeContext';
import type { ReleaseView, RuleSetView, RuntimeAckView } from '@/types/control';
const { Title, Text } = Typography;
const colors: Record<string, string> = { DRAFT: 'default', APPROVED: 'blue', DEPLOYING: 'gold', ACTIVE: 'green', FAILED: 'red' };

export default function Releases() {
  const { scope, ready } = useScope();
  const [rows, setRows] = useState<ReleaseView[]>([]); const [ruleSets, setRuleSets] = useState<RuleSetView[]>([]);
  const [loading, setLoading] = useState(false); const [open, setOpen] = useState(false);
  const [detail, setDetail] = useState<ReleaseView>(); const [acks, setAcks] = useState<RuntimeAckView[]>([]);
  const [form] = Form.useForm();
  const refresh = useCallback(() => {
    if (!ready) return; setLoading(true);
    Promise.all([listReleases(scope), listRuleSets(scope)]).then(([a, b]) => { setRows(a); setRuleSets(b); }).catch((e) => message.error(e.message)).finally(() => setLoading(false));
  }, [ready, scope]);
  useEffect(refresh, [refresh]);
  useEffect(() => {
    if (!detail || detail.releaseStatus !== 'DEPLOYING') return;
    const poll = async () => {
      try {
        const [nextAcks, nextReleases] = await Promise.all([listRuntimeAcks(scope, detail.releaseId), listReleases(scope)]);
        setAcks(nextAcks); setRows(nextReleases);
        setDetail(nextReleases.find((item) => item.releaseId === detail.releaseId) || detail);
      } catch { /* Keep the drawer stable and retry on the next interval. */ }
    };
    const timer = window.setInterval(poll, 3000);
    return () => window.clearInterval(timer);
  }, [detail, scope]);
  const run = async (label: string, action: () => Promise<ReleaseView>) => { try { await action(); message.success(`${label}已提交`); refresh(); } catch (e) { message.error((e as Error).message); } };
  const submit = async () => { await createRelease(scope, await form.validateFields()); message.success('发布单已创建'); setOpen(false); form.resetFields(); refresh(); };
  const showDetail = async (release: ReleaseView) => { setDetail(release); try { setAcks(await listRuntimeAcks(scope, release.releaseId)); } catch (e) { message.error((e as Error).message); } };
  const step = detail?.releaseStatus === 'ACTIVE' ? 3 : detail?.releaseStatus === 'DEPLOYING' ? 2 : detail?.releaseStatus === 'APPROVED' ? 1 : 0;
  return <div className="page-stack page-reveal">
    <div className="page-heading"><div><Text className="eyebrow">RELEASE CONTROL</Text><Title level={2}>发布中心</Title><Text type="secondary">编译不可变快照，并观察运行时 READY / ACTIVE 双阶段回执。</Text></div><Button type="primary" icon={<PlusOutlined />} disabled={!ready} onClick={() => setOpen(true)}>新建发布</Button></div>
    {!ready && <Alert showIcon type="warning" message="填写完整作用域后才能管理发布" />}
    <Card className="table-card"><Table<ReleaseView> rowKey="releaseId" loading={loading} dataSource={rows} pagination={false} scroll={{ x: 980 }} columns={[
      { title: '发布单', dataIndex: 'releaseNo', render: (value, row) => <div><strong>{value}</strong><div className="mono-caption">{row.releaseId}</div></div> }, { title: '类型', dataIndex: 'releaseType' },
      { title: '状态', dataIndex: 'releaseStatus', render: (value) => <Tag color={colors[value]}>{value}</Tag> }, { title: '目标快照', dataIndex: 'targetRuntimeSnapshotId', render: (value) => <span className="mono-caption">{value || '待编译'}</span> },
      { title: '更新时间', dataIndex: 'updatedAt', render: (value: string) => value?.slice(0, 16).replace('T', ' ') },
      { title: '操作', fixed: 'right', render: (_, row) => <Space><Button size="small" icon={<EyeOutlined />} onClick={() => showDetail(row)}>详情</Button>{row.releaseStatus === 'DRAFT' && <Button size="small" onClick={() => run('校验', () => validateRelease(scope, row.releaseId))}>校验编译</Button>}{row.releaseStatus === 'APPROVED' && <Button type="primary" size="small" icon={<CloudUploadOutlined />} onClick={() => run('部署', () => deployRelease(scope, row.releaseId))}>部署</Button>}</Space> },
    ]} /></Card>
    <Modal title="创建发布单" open={open} onCancel={() => setOpen(false)} onOk={submit} okText="创建草稿"><Form form={form} layout="vertical" initialValues={{ releaseType: 'FULL', expectedRuntimeCount: 1 }}><Form.Item name="ruleSetId" label="目标策略集" rules={[{ required: true }]}><Select placeholder="选择策略集" options={ruleSets.map((x) => ({ value: x.ruleSetId, label: `${x.ruleSetName} · ${x.ruleSetCode}` }))} /></Form.Item><Form.Item name="releaseType" label="发布类型"><Select options={[{ value: 'FULL', label: '全量快照' }]} /></Form.Item><Form.Item name="expectedRuntimeCount" label="预期运行时实例"><InputNumber min={1} max={100} style={{ width: '100%' }} /></Form.Item><Form.Item name="releaseNote" label="发布说明"><Input.TextArea rows={3} /></Form.Item></Form></Modal>
    <Drawer title={detail ? `发布详情 · ${detail.releaseNo}` : '发布详情'} width={720} open={!!detail} onClose={() => setDetail(undefined)}><Steps current={step} status={detail?.releaseStatus === 'FAILED' ? 'error' : 'process'} items={['草稿', '校验通过', '运行时就绪', '活动版本'].map((title) => ({ title }))} /><Descriptions className="release-descriptions" column={2} bordered size="small" items={[{ key: 'status', label: '状态', children: <Tag color={colors[detail?.releaseStatus || '']}>{detail?.releaseStatus}</Tag> }, { key: 'type', label: '发布类型', children: detail?.releaseType }, { key: 'release', label: '发布 ID', children: <span className="mono-caption">{detail?.releaseId}</span> }, { key: 'snapshot', label: '目标快照', children: <span className="mono-caption">{detail?.targetRuntimeSnapshotId || '待生成'}</span> }]} /><Title level={4}>运行时实例回执</Title><Table<RuntimeAckView> rowKey="ackId" size="small" pagination={false} dataSource={acks} locale={{ emptyText: '尚未收到运行时 ACK' }} columns={[{ title: '实例', dataIndex: 'instanceId', render: (value, row) => <div><strong>{value}</strong><div className="mono-caption">{row.runtimeType}</div></div> }, { title: '阶段', dataIndex: 'stage', render: (value) => <Tag>{value}</Tag> }, { title: '状态', dataIndex: 'status', render: (value) => <Tag color={value === 'FAILED' ? 'red' : 'green'}>{value}</Tag> }, { title: '版本', dataIndex: 'runtimeVersion' }, { title: '时间', dataIndex: 'receivedAt', render: (value: string) => value?.slice(0, 19).replace('T', ' ') }]} /></Drawer>
  </div>;
}
