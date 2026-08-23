import { useState, type FormEvent } from 'react';
import { Link } from 'react-router-dom';
import { ArrowRightOutlined, CheckOutlined, SafetyCertificateFilled } from '@ant-design/icons';

const industries = ['金融', '电商零售', '互娱/游戏', '社交/内容', '出行/本地生活', 'SaaS/互联网', '其他'];
const scenarios = ['账号与身份安全', '支付与交易风险', '营销与权益防刷', 'API 与流量防滥用', '多个场景'];
const volumes = ['< 100 万 / 月', '100 万–1000 万 / 月', '1000 万–1 亿 / 月', '> 1 亿 / 月', '尚未评估'];

const Trial: React.FC = () => {
  const [submitted, setSubmitted] = useState(false);

  const handleSubmit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    // 官网表单仅创建线索或试用申请，不直接创建生产租户。
    // 真实环境此处应调用线索接口并带反滥用控制；当前为前端演示态。
    setSubmitted(true);
    window.scrollTo({ top: 0, behavior: 'smooth' });
  };

  if (submitted) {
    return (
      <section className="trial-shell">
        <div className="trial-success">
          <div className="check">
            <CheckOutlined />
          </div>
          <h2>申请已提交</h2>
          <p>
            我们会在 1
            个工作日内通过工作邮箱与你联系，并准备接入向导。自助试用需经过邮箱验证、企业基本信息校验和反滥用控制后开通。
          </p>
          <div className="success-actions">
            <Link className="hero-primary" to="/console">
              先体验控制台 <ArrowRightOutlined />
            </Link>
            <Link className="hero-secondary" to="/docs">
              查看接入文档
            </Link>
          </div>
        </div>
      </section>
    );
  }

  return (
    <section className="trial-shell">
      <span className="section-kicker">START FREE TRIAL</span>
      <h1 className="trial-title">申请试用</h1>
      <p className="trial-intro">
        填写以下信息，我们为你开通开发者版额度并准备接入向导。带 <span className="req">* </span>
        为必填项。
      </p>

      <form className="trial-form" onSubmit={handleSubmit}>
        <div className="trial-field">
          <label htmlFor="name">
            姓名 <span className="req">*</span>
          </label>
          <input id="name" name="name" required placeholder="如何称呼你" />
        </div>
        <div className="trial-field">
          <label htmlFor="email">
            工作邮箱 <span className="req">*</span>
          </label>
          <input id="email" name="email" type="email" required placeholder="you@company.com" />
        </div>
        <div className="trial-field">
          <label htmlFor="company">
            企业名称 <span className="req">*</span>
          </label>
          <input id="company" name="company" required placeholder="企业或团队名称" />
        </div>
        <div className="trial-field">
          <label htmlFor="industry">所属行业</label>
          <select id="industry" name="industry" defaultValue="">
            <option value="" disabled>
              请选择
            </option>
            {industries.map((item) => (
              <option key={item} value={item}>
                {item}
              </option>
            ))}
          </select>
        </div>
        <div className="trial-field">
          <label htmlFor="scenario">主要场景</label>
          <select id="scenario" name="scenario" defaultValue="">
            <option value="" disabled>
              请选择
            </option>
            {scenarios.map((item) => (
              <option key={item} value={item}>
                {item}
              </option>
            ))}
          </select>
        </div>
        <div className="trial-field">
          <label htmlFor="volume">预估月事件量</label>
          <select id="volume" name="volume" defaultValue="">
            <option value="" disabled>
              请选择
            </option>
            {volumes.map((item) => (
              <option key={item} value={item}>
                {item}
              </option>
            ))}
          </select>
        </div>
        <div className="trial-field full">
          <label htmlFor="note">业务场景与峰值流量说明</label>
          <textarea id="note" name="note" placeholder="例如：营销活动峰值约 5k EPS，主要防薅羊毛" />
        </div>
        <p className="trial-notice">
          <SafetyCertificateFilled style={{ color: 'var(--lime)', marginRight: 8 }} />
          官网表单仅创建线索或试用申请，不直接创建生产租户。自助试用需经过邮箱验证、企业基本信息校验和反滥用控制；提交即表示你同意我们的隐私政策与服务条款。
        </p>
        <button type="submit" className="trial-submit">
          提交申请 <ArrowRightOutlined />
        </button>
      </form>
    </section>
  );
};

export default Trial;
