import { Link } from 'react-router-dom';
import {
  ApartmentOutlined,
  ArrowRightOutlined,
  CheckOutlined,
  DatabaseOutlined,
  LockOutlined,
  RadarChartOutlined,
  ThunderboltOutlined,
} from '@ant-design/icons';

const capabilities = [
  {
    icon: <ThunderboltOutlined />,
    index: '01',
    title: '在线决策',
    copy: '统一接入登录、支付、提现与营销请求，在一次调用中完成特征计算、规则编排与风险处置，毫秒级返回可解释结果。',
    meta: 'P95 LATENCY < 200MS',
  },
  {
    icon: <RadarChartOutlined />,
    index: '02',
    title: '流式检测',
    copy: '基于 Flink CEP 识别频次、序列、窗口与团伙行为，让跨事件风险在发生过程中被发现，而非事后补救。',
    meta: 'FLINK CEP / EVENT-TIME',
  },
  {
    icon: <ApartmentOutlined />,
    index: '03',
    title: '策略中心',
    copy: '规则、规则集、灰度、版本与回放在一个工作台完成，业务与风控共同维护策略，发布前可仿真、可对比、可回滚。',
    meta: 'VERSIONED & EXPLAINABLE',
  },
  {
    icon: <DatabaseOutlined />,
    index: '04',
    title: '风险运营',
    copy: '决策事实不可变，命中解释、人工反馈、业务处置与案件状态机形成闭环，让每个结果可追溯、可衡量。',
    meta: 'CASE · AUDIT · FEEDBACK',
  },
];

const pipeline = [
  { icon: <ThunderboltOutlined />, no: '01', name: '在线决策', sub: 'SYNC API' },
  { icon: <RadarChartOutlined />, no: '02', name: '流式检测', sub: 'FLINK CEP' },
  { icon: <ApartmentOutlined />, no: '03', name: '策略中心', sub: 'VERSIONED' },
  { icon: <DatabaseOutlined />, no: '04', name: '风险运营', sub: 'CASE LOOP' },
];

const Product: React.FC = () => {
  return (
    <>
      <section className="page-hero" id="top">
        <span className="section-kicker">PRODUCT SYSTEM</span>
        <h1>
          不是规则列表，
          <br />
          <em>是一套持续运转的决策系统。</em>
        </h1>
        <p>
          把数据接入、风险识别、策略决策、处置反馈与效果分析连成闭环，让风控能力从一次性交付变为可运营的基础设施。四个能力域共享同一套事件模型与规则版本体系。
        </p>
        <div className="hero-actions">
          <Link className="hero-primary" to="/trial">
            申请试用 <ArrowRightOutlined />
          </Link>
          <Link className="hero-secondary" to="/architecture">
            查看架构
          </Link>
        </div>
      </section>

      <section className="landing-section product-section">
        <div className="section-heading">
          <div>
            <span className="section-kicker">CAPABILITIES / 01</span>
            <h2>四个能力域，一套语义。</h2>
          </div>
          <p>在线决策与流式检测共享同一套规则语义与版本体系；策略中心负责编排，风险运营负责闭环。</p>
        </div>
        <div className="capability-grid">
          {capabilities.map((item) => (
            <article className="capability-card" key={item.index}>
              <div className="capability-card-top">
                <span className="capability-icon">{item.icon}</span>
                <em>{item.index}</em>
              </div>
              <h3>{item.title}</h3>
              <p>{item.copy}</p>
              <span className="capability-meta">{item.meta}</span>
            </article>
          ))}
        </div>
      </section>

      <section className="landing-section architecture-section">
        <div className="architecture-copy">
          <span className="section-kicker">PIPELINE / 02</span>
          <h2>
            从一次请求，
            <br />
            到完整闭环。
          </h2>
          <p>同步决策解决业务准入，流式检测发现行为序列，策略中心编排规则，风险运营收口处置与反馈。</p>
          <ul>
            <li>
              <CheckOutlined /> 同步与流式共享规则快照与事实模型
            </li>
            <li>
              <CheckOutlined /> 决策结果带命中规则与上下文，可解释
            </li>
            <li>
              <CheckOutlined /> 处置回传延迟到达，不阻塞风控响应
            </li>
          </ul>
          <Link className="hero-secondary" to="/solutions">
            查看应用场景 <ArrowRightOutlined />
          </Link>
        </div>
        <div className="architecture-visual" aria-label="RiskFlow 决策闭环">
          <div className="plane-label">
            <span>DECISION LOOP</span>
            <b>END-TO-END</b>
          </div>
          <div className="architecture-flow">
            {pipeline.map((node, i) => (
              <div className={`flow-node${i === 0 ? ' active' : ''}`} key={node.no}>
                {node.icon}
                <span>{node.no}</span>
                <strong>{node.name}</strong>
                <small>{node.sub}</small>
              </div>
            ))}
          </div>
          <div className="control-plane">
            <span>SHARED SEMANTICS</span>
            <div>
              <b>Event Model</b>
              <b>Rule Snapshot</b>
              <b>Decision Fact</b>
              <b>Tenant Scope</b>
            </div>
          </div>
          <div className="architecture-metrics">
            <span>
              <small>ONLINE P95</small>
              <strong>&lt;200ms</strong>
              <em>TARGET</em>
            </span>
            <span>
              <small>STREAM P95</small>
              <strong>&lt;10s</strong>
              <em>POST PATTERN</em>
            </span>
            <span>
              <small>EXPLAINABLE</small>
              <strong>100%</strong>
              <em>RESULTS</em>
            </span>
          </div>
        </div>
      </section>

      <section className="landing-section security-section">
        <div className="section-heading">
          <div>
            <span className="section-kicker">DESIGN PRINCIPLE / 03</span>
            <h2>规则执行核心，保持无状态。</h2>
          </div>
          <p>
            决策内核只接受快照与上下文输入，MySQL、Redis、Kafka、HTTP 调用通过 Adapter
            接入。控制面短时故障不影响已发布配置继续运行。
          </p>
        </div>
        <div className="security-grid">
          <article>
            <span>01</span>
            <h3>无状态内核</h3>
            <p>规则编译与执行不持有可变状态，相同输入与配置版本可复现相同结果。</p>
          </article>
          <article>
            <span>02</span>
            <h3>Adapter 边界</h3>
            <p>所有外部副作用经 Adapter 接入，统一超时、重试、幂等与可观测日志。</p>
          </article>
          <article>
            <span>03</span>
            <h3>不可变快照</h3>
            <p>配置采用不可变运行档案与 PREPARE/ACTIVATE 协议，不再以 MySQL 轮询为目标方案。</p>
          </article>
          <article>
            <span>04</span>
            <h3>租户隔离</h3>
            <p>租户上下文贯穿鉴权、计算、存储、消息与审计，跨租户泄露为零。</p>
          </article>
        </div>
      </section>

      <section className="contact-section" id="contact">
        <div className="contact-aura" aria-hidden="true" />
        <div className="contact-copy">
          <span className="section-kicker">GET STARTED</span>
          <h2>用一个场景，验证这套系统。</h2>
          <p>创建试用应用，5 分钟内拿到第一笔决策结果。</p>
        </div>
        <div className="contact-action">
          <Link className="contact-primary" to="/trial">
            申请试用 <ArrowRightOutlined />
          </Link>
          <Link className="contact-secondary" to="/docs">
            查看接入文档
          </Link>
        </div>
      </section>
    </>
  );
};

export default Product;
