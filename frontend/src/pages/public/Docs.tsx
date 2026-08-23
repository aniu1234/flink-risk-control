import { Link } from 'react-router-dom';
import {
  ApiOutlined,
  ArrowRightOutlined,
  CodeOutlined,
  FileTextOutlined,
  PlayCircleOutlined,
  ThunderboltOutlined,
} from '@ant-design/icons';

const resources = [
  {
    icon: <PlayCircleOutlined />,
    title: '快速开始',
    copy: '创建应用 → 获取测试凭证 → 发送首个事件 → 查看首个决策，5 分钟跑通主链路。',
    meta: 'ONBOARDING',
  },
  {
    icon: <ApiOutlined />,
    title: 'API 文档',
    copy: 'Decision API、事件 API、反馈 API 与管理 OpenAPI，按版本展示请求、响应、错误码、幂等与限流。',
    meta: 'OPENAPI 3.1',
  },
  {
    icon: <CodeOutlined />,
    title: 'SDK',
    copy: 'Java、JavaScript、Go 等 SDK，封装初始化、签名、重试、超时与版本兼容。',
    meta: 'MULTI-LANGUAGE',
  },
  {
    icon: <FileTextOutlined />,
    title: '事件模型',
    copy: '事件信封 Schema、字段字典、样例与变更记录，支持在线校验与协议版本兼容性说明。',
    meta: 'JSON SCHEMA',
  },
  {
    icon: <ThunderboltOutlined />,
    title: '场景示例',
    copy: '提供秒杀下单前风控示例，覆盖稳定幂等键、规则动作映射、超时与显式降级处理。',
    meta: 'FLASH SALE · SANDBOX',
  },
  {
    icon: <ApiOutlined />,
    title: 'API 观察',
    copy: '调用日志、延迟、错误与限流，按应用和环境查询，不展示 Secret。',
    meta: 'OBSERVABILITY',
  },
];

const quickstart = [
  { no: 'STEP 01', title: '创建应用', copy: '在租户工作台创建应用与 DEV 环境，获取一次性凭证。' },
  { no: 'STEP 02', title: '发送事件', copy: '按事件信封投递登录、订单或活动事件到接入端点。' },
  { no: 'STEP 03', title: '调用决策', copy: '调用 Decision API，带幂等键，获取风险等级与命中规则。' },
  { no: 'STEP 04', title: '查看结果', copy: '在风险中心查看决策事实、事件链与处置建议。' },
];

const Docs: React.FC = () => {
  return (
    <>
      <section className="page-hero" id="top">
        <span className="section-kicker">DEVELOPERS</span>
        <h1>
          降低接入门槛，
          <br />
          <em>从第一个事件开始。</em>
        </h1>
        <p>
          快速开始、API、SDK、事件协议与沙箱工具，让技术接入方不接触生产数据即可完成联调。所有契约以 OpenAPI、AsyncAPI
          与 JSON Schema 为权威来源。
        </p>
        <div className="hero-actions">
          <Link className="hero-primary" to="/trial">
            申请试用 <ArrowRightOutlined />
          </Link>
          <Link className="hero-secondary" to="/console">
            进入控制台
          </Link>
        </div>
      </section>

      <section className="landing-section product-section">
        <div className="section-heading">
          <div>
            <span className="section-kicker">RESOURCES / 01</span>
            <h2>开发者资源总览。</h2>
          </div>
          <p>覆盖从接入到观测的完整链路，前端 DTO 由 OpenAPI 生成，禁止手工复制服务端契约。</p>
        </div>
        <div className="docs-grid">
          {resources.map((item) => (
            <article className="docs-card" key={item.title}>
              <div className="docs-icon">{item.icon}</div>
              <h3>{item.title}</h3>
              <p>{item.copy}</p>
              <span className="docs-meta">{item.meta}</span>
            </article>
          ))}
        </div>
      </section>

      <section className="landing-section scenes-section">
        <div className="section-heading compact">
          <div>
            <span className="section-kicker">QUICK START / 02</span>
            <h2>四步跑通主链路。</h2>
          </div>
          <p>从创建应用到查看首个决策，标准接入在数天内完成首个场景联调。</p>
        </div>
        <div className="quickstart">
          {quickstart.map((step) => (
            <div className="step" key={step.no}>
              <b>{step.no}</b>
              <h4>{step.title}</h4>
              <p>{step.copy}</p>
            </div>
          ))}
        </div>
      </section>

      <section className="contact-section" id="contact">
        <div className="contact-aura" aria-hidden="true" />
        <div className="contact-copy">
          <span className="section-kicker">CHANGELOG &amp; STATUS</span>
          <h2>变更提前通知，故障可见。</h2>
          <p>破坏性变更走弃用计划，服务状态与维护公告按影响租户投递。</p>
        </div>
        <div className="contact-action">
          <Link className="contact-primary" to="/support">
            查看服务状态 <ArrowRightOutlined />
          </Link>
          <Link className="contact-secondary" to="/support">
            帮助中心
          </Link>
        </div>
      </section>
    </>
  );
};

export default Docs;
