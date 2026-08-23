import { Link } from 'react-router-dom';
import {
  ArrowRightOutlined,
  RadarChartOutlined,
  SafetyCertificateFilled,
  ThunderboltOutlined,
} from '@ant-design/icons';
import { portalCards } from './publicNav';

const scenesTeaser = [
  {
    tag: 'ACCOUNT',
    title: '账号与身份安全',
    copy: '撞库、盗号、设备异常、异地登录与批量注册。',
  },
  {
    tag: 'TRANSACTION',
    title: '支付与交易风险',
    copy: '异常下单、支付欺诈、盗刷套现与交易争议。',
  },
  {
    tag: 'GROWTH',
    title: '营销与权益防刷',
    copy: '优惠券套利、活动刷量与渠道流量作弊。',
  },
];

const Home: React.FC = () => {
  return (
    <>
      <section className="landing-hero" id="top">
        <div className="hero-aura" aria-hidden="true" />
        <div className="hero-copy">
          <div className="hero-eyebrow">
            <span /> 企业级实时风控 SaaS
          </div>
          <h1>
            让每一次关键交互，
            <br />
            <em>都先经过智能决策。</em>
          </h1>
          <p>在线决策、流式检测与多租户安全隔离融为一体。用一套可解释的风控云，守住登录、交易与营销增长。</p>
          <div className="hero-actions">
            <Link className="hero-primary" to="/trial">
              申请试用 <ArrowRightOutlined />
            </Link>
            <Link className="hero-secondary" to="/architecture">
              查看产品架构
            </Link>
          </div>
          <div className="hero-proof">
            <span>
              <strong>&lt; 200ms</strong> 在线决策目标
            </span>
            <span>
              <strong>7×24</strong> 实时行为检测
            </span>
            <span>
              <strong>Tenant-first</strong> 全链路隔离
            </span>
          </div>
        </div>

        <div className="hero-product" aria-label="实时风控决策界面示意">
          <div className="product-topbar">
            <div className="product-dots">
              <i />
              <i />
              <i />
            </div>
            <span>LIVE DECISION ENGINE</span>
            <b>
              <i /> HEALTHY
            </b>
          </div>
          <div className="product-grid">
            <div className="signal-panel">
              <span className="panel-kicker">SIGNAL STREAM</span>
              <div className="signal-row">
                <i className="signal-cyan" />
                <span>LOGIN</span>
                <b>device_risk</b>
                <em>12ms</em>
              </div>
              <div className="signal-row">
                <i className="signal-lime" />
                <span>ORDER</span>
                <b>velocity_3m</b>
                <em>18ms</em>
              </div>
              <div className="signal-row">
                <i className="signal-violet" />
                <span>COUPON</span>
                <b>graph_match</b>
                <em>23ms</em>
              </div>
              <div className="signal-wave" aria-hidden="true">
                <i />
                <i />
                <i />
                <i />
                <i />
                <i />
                <i />
                <i />
                <i />
                <i />
              </div>
            </div>
            <div className="decision-panel">
              <span className="panel-kicker">DECISION / RF-94028</span>
              <div className="decision-score">
                <div>
                  <span>87</span>
                  <small>RISK SCORE</small>
                </div>
                <b>HIGH</b>
              </div>
              <div className="decision-path">
                <span className="done">01</span>
                <i />
                <span className="done">02</span>
                <i />
                <span className="active">03</span>
              </div>
              <div className="decision-copy">
                <span>ACTION</span>
                <strong>BLOCK &amp; REVIEW</strong>
              </div>
              <div className="decision-meta">
                <span>Matched rules</span>
                <b>4 / 268</b>
              </div>
              <div className="decision-meta">
                <span>Snapshot</span>
                <b>prod.2026.08.16</b>
              </div>
            </div>
          </div>
          <div className="product-footer">
            <span>
              <i /> 2,841 events / sec
            </span>
            <span>
              P95 latency <b>86ms</b>
            </span>
            <span>
              Tenant <b>ACME / PROD</b>
            </span>
          </div>
        </div>
      </section>

      <section className="principle-strip" aria-label="产品原则">
        <span>ONLINE DECISION</span>
        <i />
        <span>STREAM DETECTION</span>
        <i />
        <span>EXPLAINABLE POLICY</span>
        <i />
        <span>TENANT-FIRST</span>
      </section>

      <section className="landing-section product-section" id="product">
        <div className="section-heading">
          <div>
            <span className="section-kicker">PLATFORM / 01</span>
            <h2>
              一套系统，
              <br />
              覆盖风控全链路。
            </h2>
          </div>
          <p>
            从事件接入到风险处置反馈，把风控能力从一次性交付变为可运营的基础设施。选择你想了解的部分，进入对应能力详情。
          </p>
        </div>
        <div className="home-portal-grid">
          {portalCards.map((card) => (
            <Link key={card.title} className="home-portal-card" to={card.to}>
              <span className="card-kicker">{card.kicker}</span>
              <h3>{card.title}</h3>
              <p>{card.copy}</p>
              <span className="card-go">
                查看详情 <ArrowRightOutlined />
              </span>
            </Link>
          ))}
        </div>
      </section>

      <section className="landing-section scenes-section">
        <div className="section-heading compact">
          <div>
            <span className="section-kicker">USE CASES / 02</span>
            <h2>从账号安全，到每一笔增长。</h2>
          </div>
          <p>以统一事件模型和策略资产覆盖不同风险域，降低重复建设成本。</p>
        </div>
        <div className="scene-grid">
          {scenesTeaser.map((scene, index) => (
            <article key={scene.title}>
              <span className="scene-number">{String(index + 1).padStart(2, '0')}</span>
              <div className="scene-tag">{scene.tag}</div>
              <h3>{scene.title}</h3>
              <p>{scene.copy}</p>
            </article>
          ))}
        </div>
        <div className="section-heading compact home-explore">
          <div>
            <span className="section-kicker">EXPLORE</span>
            <h2>查看完整解决方案</h2>
          </div>
          <Link className="hero-secondary" to="/solutions">
            进入解决方案 <ArrowRightOutlined />
          </Link>
        </div>
      </section>

      <section className="contact-section" id="contact">
        <div className="contact-aura" aria-hidden="true" />
        <div className="contact-copy">
          <span className="section-kicker">BUILD WITH CONFIDENCE</span>
          <h2>
            把风险判断，
            <br />
            变成增长的确定性。
          </h2>
          <p>带上你的业务场景和峰值流量，我们会为你准备一场 45 分钟的产品与架构演示。</p>
        </div>
        <div className="contact-action">
          <Link className="contact-primary" to="/trial">
            申请试用 <ArrowRightOutlined />
          </Link>
          <Link className="contact-secondary" to="/console">
            先体验控制台
          </Link>
          <span>工作日 1 个工作日内响应</span>
        </div>
      </section>
    </>
  );
};

export default Home;
