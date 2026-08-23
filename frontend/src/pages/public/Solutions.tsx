import { Link } from 'react-router-dom';
import { ArrowRightOutlined } from '@ant-design/icons';

const solutions = [
  {
    tag: 'ACCOUNT',
    title: '账号与身份安全',
    problem: '撞库、盗号、设备异常、异地登录、批量注册与 API 滥用。',
    abilities: ['设备指纹', '行为序列', '关系识别', '注册风控'],
    pattern: '5 分钟内登录失败 > 5 次 / 异地 + 新设备登录',
  },
  {
    tag: 'TRANSACTION',
    title: '支付与交易风险',
    problem: '异常下单、支付欺诈、盗刷、套现、提现风险与交易争议。',
    abilities: ['频次窗口', '金额画像', '实时拦截', '提现阻断'],
    pattern: '1 小时内大额订单 > 3 笔 / 画像突变',
  },
  {
    tag: 'GROWTH',
    title: '营销与权益防刷',
    problem: '优惠券套利、活动刷量、羊毛党团伙与渠道流量作弊。',
    abilities: ['团伙网络', '活动策略', '名单联动', '权益熔断'],
    pattern: '10 分钟内同设备参与活动 > 5 次',
  },
  {
    tag: 'API ABUSE',
    title: 'API 与流量防滥用',
    problem: '接口刷量、机器人爬取、凭证泄漏、撞库探测与限流绕过。',
    abilities: ['调用画像', '速率策略', '凭证审计', '异常聚类'],
    pattern: '单凭证短时高频 / 模式异常调用',
  },
];

const Solutions: React.FC = () => {
  return (
    <>
      <section className="page-hero" id="top">
        <span className="section-kicker">SOLUTIONS</span>
        <h1>
          以统一事件模型，
          <br />
          <em>覆盖不同风险域。</em>
        </h1>
        <p>
          无论账号、交易、营销还是 API
          流量，都接入同一套事件信封与策略资产。减少重复建设，让风控能力在场景间复用，新场景只需配置规则而非重建系统。
        </p>
        <div className="hero-actions">
          <Link className="hero-primary" to="/trial">
            试用你的场景 <ArrowRightOutlined />
          </Link>
          <Link className="hero-secondary" to="/product">
            了解产品能力
          </Link>
        </div>
      </section>

      <section className="landing-section product-section">
        <div className="section-heading">
          <div>
            <span className="section-kicker">SCENARIOS / 01</span>
            <h2>四个场景，同一底座。</h2>
          </div>
          <p>每个场景都有标准 CEP 模式与可配置规则，命中后产出可解释的风险等级与建议动作。</p>
        </div>
        <div className="solution-grid">
          {solutions.map((item, index) => (
            <article key={item.title}>
              <span className="scene-number">{String(index + 1).padStart(2, '0')}</span>
              <div className="scene-tag">{item.tag}</div>
              <h3>{item.title}</h3>
              <p>{item.problem}</p>
              <ul>
                {item.abilities.map((ability) => (
                  <li key={ability}>{ability}</li>
                ))}
              </ul>
              <p style={{ marginTop: 22, color: '#5f6973', fontSize: 12 }}>典型模式 · {item.pattern}</p>
            </article>
          ))}
        </div>
      </section>

      <section className="landing-section scenes-section">
        <div className="section-heading compact">
          <div>
            <span className="section-kicker">HOW IT MAPS / 02</span>
            <h2>从业务问题到风控动作，四步。</h2>
          </div>
          <p>统一的事件信封与策略版本，让新场景接入只需定义事件与配置规则。</p>
        </div>
        <div className="quickstart">
          <div className="step">
            <b>STEP 01</b>
            <h4>接入事件</h4>
            <p>按事件协议投递登录、订单、活动与调用日志，带租户与应用上下文。</p>
          </div>
          <div className="step">
            <b>STEP 02</b>
            <h4>配置模式</h4>
            <p>用 CEP 模式表达频次、序列与窗口，或用 Aviator 表达式定义规则。</p>
          </div>
          <div className="step">
            <b>STEP 03</b>
            <h4>沙箱测试</h4>
            <p>用样例或历史回放评估命中与变化，发布前完成差异对比。</p>
          </div>
          <div className="step">
            <b>STEP 04</b>
            <h4>发布处置</h4>
            <p>审批、灰度、发布到 PROD，命中后输出拦截、审核或告警动作。</p>
          </div>
        </div>
      </section>

      <section className="contact-section" id="contact">
        <div className="contact-aura" aria-hidden="true" />
        <div className="contact-copy">
          <span className="section-kicker">YOUR SCENARIO</span>
          <h2>不确定你的场景是否覆盖？</h2>
          <p>带上业务问题，我们一起把它翻译成事件与规则。</p>
        </div>
        <div className="contact-action">
          <Link className="contact-primary" to="/trial">
            申请试用 <ArrowRightOutlined />
          </Link>
          <Link className="contact-secondary" to="/support">
            联系顾问
          </Link>
        </div>
      </section>
    </>
  );
};

export default Solutions;
