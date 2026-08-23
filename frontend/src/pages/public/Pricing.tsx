import { useState } from 'react';
import { Link } from 'react-router-dom';
import { ArrowRightOutlined, CheckOutlined } from '@ant-design/icons';

const faqs = [
  [
    'RiskFlow 适合哪些业务？',
    '适用于账号安全、支付交易、信贷准入、营销反作弊、内容与 API 防滥用等需要实时判断的业务。平台以事件和决策为核心，不绑定单一行业。',
  ],
  [
    '接入现有系统需要多久？',
    '标准 REST API 与 Webhook 可在数天内完成首个场景联调；复杂场景可通过 SDK、消息流和批量数据通道逐步接入。',
  ],
  [
    '多租户之间如何隔离？',
    '每次请求都会解析 Tenant、Application 与 Environment 上下文，并将其注入权限、策略、特征、Topic、存储键和审计记录。企业版还可选择专属计算与存储资源。',
  ],
  [
    '价格是否包含超额用量？',
    '套餐包含对应事件额度。超出后可以按量扩展或升级套餐；企业客户可根据峰值吞吐、数据保留和 SLA 组合定价。',
  ],
  [
    '试用版有哪些限制？',
    '开发者版提供 50 万事件/月、2 个应用、20 条生效规则与 7 天数据保留，仅含 DEV/TEST 环境。正式生产需升级到专业版或企业版。',
  ],
];

const Pricing: React.FC = () => {
  const [annualBilling, setAnnualBilling] = useState(true);

  return (
    <>
      <section className="page-hero" id="top">
        <span className="section-kicker">PRICING</span>
        <h1>
          从验证场景，
          <br />
          <em>到关键业务。</em>
        </h1>
        <p>套餐按月度事件量、策略规模与服务等级划分。所有版本都包含核心在线决策能力，可随时升级或降配。</p>
      </section>

      <section className="landing-section pricing-section" id="pricing">
        <div className="pricing-heading">
          <div>
            <span className="section-kicker">PLANS</span>
            <h2>三档套餐，按需扩展。</h2>
            <p>公测建议价，正式商务条款以合同为准；超额事件量、数据保留与专属资源可按需扩展。</p>
          </div>
          <div className="billing-toggle" aria-label="计费周期">
            <button type="button" className={!annualBilling ? 'active' : ''} onClick={() => setAnnualBilling(false)}>
              月付
            </button>
            <button type="button" className={annualBilling ? 'active' : ''} onClick={() => setAnnualBilling(true)}>
              年付 <span>省 2 个月</span>
            </button>
          </div>
        </div>

        <div className="pricing-grid">
          <article className="price-card">
            <span className="plan-kicker">DEVELOPER</span>
            <h3>开发者版</h3>
            <p>快速验证第一个风险场景。</p>
            <div className="price">
              <small>¥</small>
              <strong>0</strong>
              <em>/ 月</em>
            </div>
            <Link className="plan-button secondary" to="/trial">
              免费开始 <ArrowRightOutlined />
            </Link>
            <ul>
              <li>
                <CheckOutlined /> 50 万事件 / 月
              </li>
              <li>
                <CheckOutlined /> 2 个应用 · 20 条生效规则
              </li>
              <li>
                <CheckOutlined /> 7 天数据保留
              </li>
              <li>
                <CheckOutlined /> DEV / TEST 环境
              </li>
            </ul>
          </article>

          <article className="price-card featured">
            <div className="popular-tag">MOST POPULAR</div>
            <span className="plan-kicker">PROFESSIONAL</span>
            <h3>专业版</h3>
            <p>面向正式生产与风控团队协作。</p>
            <div className="price">
              <small>¥</small>
              <strong>{annualBilling ? '3,333' : '3,999'}</strong>
              <em>/ 月</em>
            </div>
            <span className="billing-note">{annualBilling ? '¥39,996 / 年，一次性支付' : '按月支付，可随时升级'}</span>
            <Link className="plan-button primary" to="/trial">
              预约开通 <ArrowRightOutlined />
            </Link>
            <ul>
              <li>
                <CheckOutlined /> 2,000 万事件 / 月
              </li>
              <li>
                <CheckOutlined /> 10 个应用 · 300 条生效规则
              </li>
              <li>
                <CheckOutlined /> 90 天数据保留
              </li>
              <li>
                <CheckOutlined /> PROD · Webhook · 案件审核
              </li>
            </ul>
          </article>

          <article className="price-card">
            <span className="plan-kicker">ENTERPRISE</span>
            <h3>企业版</h3>
            <p>关键业务、专属资源与合规要求。</p>
            <div className="price custom">
              <strong>定制</strong>
            </div>
            <Link className="plan-button secondary" to="/trial">
              联系顾问 <ArrowRightOutlined />
            </Link>
            <ul>
              <li>
                <CheckOutlined /> 1 亿+ 事件 / 月
              </li>
              <li>
                <CheckOutlined /> 专属 Topic、计算与存储
              </li>
              <li>
                <CheckOutlined /> SSO · 高级 RBAC · 自定义审计
              </li>
              <li>
                <CheckOutlined /> 99.99% SLA 与专属支持
              </li>
            </ul>
          </article>
        </div>
        <p className="pricing-footnote">
          以上为公测建议价，正式商务条款以合同为准；超额事件量、数据保留与专属资源可按需扩展。
        </p>
      </section>

      <section className="landing-section faq-section">
        <div className="faq-heading">
          <span className="section-kicker">FAQ</span>
          <h2>
            开始之前，
            <br />
            你可能还想知道。
          </h2>
        </div>
        <div className="faq-list">
          {faqs.map(([question, answer], index) => (
            <details key={question} open={index === 0}>
              <summary>
                <span>{String(index + 1).padStart(2, '0')}</span>
                <strong>{question}</strong>
                <i>+</i>
              </summary>
              <p>{answer}</p>
            </details>
          ))}
        </div>
      </section>

      <section className="contact-section" id="contact">
        <div className="contact-aura" aria-hidden="true" />
        <div className="contact-copy">
          <span className="section-kicker">START FREE</span>
          <h2>从开发者版开始，零成本验证。</h2>
          <p>注册即获 50 万事件/月额度，5 分钟拿到第一笔决策。</p>
        </div>
        <div className="contact-action">
          <Link className="contact-primary" to="/trial">
            申请试用 <ArrowRightOutlined />
          </Link>
          <Link className="contact-secondary" to="/console">
            进入控制台
          </Link>
        </div>
      </section>
    </>
  );
};

export default Pricing;
