import { ArrowRightOutlined, CheckCircleFilled, CloudServerOutlined, RadarChartOutlined, SafetyCertificateOutlined } from '@ant-design/icons';
import { Alert, Button, Card, Col, Progress, Row, Skeleton, Tag, Typography } from 'antd';
import { useQuery } from '@tanstack/react-query';
import { useNavigate } from 'react-router-dom';
import { listReleases, listRuleSets } from '@/api/control';
import { controlQueryKeys } from '@/api/query';
import { useScope } from '@/app/ScopeContext';
const { Title, Text } = Typography;

export default function Overview() {
  const navigate = useNavigate();
  const { scope, ready } = useScope();
  const ruleSetsQuery = useQuery({ queryKey: controlQueryKeys.ruleSets(scope), queryFn: ({ signal }) => listRuleSets(scope, signal), enabled: ready });
  const releasesQuery = useQuery({
    queryKey: controlQueryKeys.releases(scope),
    queryFn: ({ signal }) => listReleases(scope, signal),
    enabled: ready,
    refetchInterval: (query) => query.state.data?.some((item) => item.releaseStatus === 'DEPLOYING') ? 3000 : false,
  });
  const rules = ruleSetsQuery.data || [];
  const releases = releasesQuery.data || [];
  const error = ruleSetsQuery.error || releasesQuery.error;
  const loading = ruleSetsQuery.isFetching || releasesQuery.isFetching;
  const active = releases.find((item) => item.releaseStatus === 'ACTIVE');
  const deploying = releases.filter((item) => item.releaseStatus === 'DEPLOYING').length;
  return <div className="page-stack page-reveal">
    <section className="hero-panel"><div><Text className="eyebrow">RUNTIME CONTROL / LIVE</Text><Title>把每一次风险判断，<br />变成可解释的实时动作。</Title><Text className="hero-copy">策略编辑、快照编译与运行时发布，在同一个可信链路中完成。</Text></div><div className="runtime-orbit"><span className="orbit-pulse" /><CloudServerOutlined /><strong>{active ? 'ACTIVE' : 'STANDBY'}</strong><small>{active?.releaseNo || '等待首个发布'}</small></div></section>
    {!ready && <Alert showIcon type="warning" message="先在顶部填写完整的租户、工作空间、应用和环境上下文" />}
    {error && <Alert showIcon type="error" message="控制面暂不可用" description={(error as Error).message} />}
    {loading ? <Skeleton active /> : <Row gutter={[16, 16]}>
      <Col xs={24} md={8}><Card className="metric-card"><SafetyCertificateOutlined /><Text>策略集</Text><strong>{rules.length}</strong><small>{rules.filter((x) => x.status === 'ACTIVE').length} 个已激活</small></Card></Col>
      <Col xs={24} md={8}><Card className="metric-card"><RadarChartOutlined /><Text>发布中</Text><strong>{deploying}</strong><small>等待运行时双阶段确认</small></Card></Col>
      <Col xs={24} md={8}><Card className="metric-card"><CheckCircleFilled /><Text>活动版本</Text><strong>{active ? '1' : '0'}</strong><small>{active?.updatedAt?.slice(0, 16).replace('T', ' ') || '尚未激活'}</small></Card></Col>
    </Row>}
    <Row gutter={[16, 16]}><Col xs={24} lg={15}><Card className="flow-card" title="发布轨道" extra={<Tag color="gold">TWO-PHASE</Tag>}><div className="release-track">{['草稿', '校验与编译', '运行时就绪', '全量激活'].map((label, index) => <div className="track-step" key={label}><span>{String(index + 1).padStart(2, '0')}</span><strong>{label}</strong><Progress percent={index < 2 || active ? 100 : 18} showInfo={false} strokeColor="#e87931" /></div>)}</div></Card></Col><Col xs={24} lg={9}><Card className="next-card"><Text className="eyebrow">NEXT ACTION</Text><Title level={3}>建立第一条策略发布链路</Title><Text type="secondary">创建策略集，再生成发布单并观察 PREPARE / ACTIVATE 状态。</Text><Button type="primary" onClick={() => navigate('/console/strategies')}>进入策略中心 <ArrowRightOutlined /></Button></Card></Col></Row>
  </div>;
}
