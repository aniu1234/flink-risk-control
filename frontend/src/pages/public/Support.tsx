import { Link } from 'react-router-dom';
import {
  ArrowRightOutlined,
  BellOutlined,
  HeartOutlined,
  MailOutlined,
  NotificationOutlined,
  ToolOutlined,
} from '@ant-design/icons';

const channels = [
  {
    icon: <ToolOutlined />,
    title: '帮助中心',
    copy: '接入、计费、规则与配置常见问题，按主题检索文档与操作指引。',
  },
  {
    icon: <NotificationOutlined />,
    title: '服务状态',
    copy: '实时查看 API、决策、流式计算与发布链路的服务状态与历史事件。',
    status: true,
  },
  {
    icon: <BellOutlined />,
    title: '公告与通知',
    copy: '版本发布、维护窗口、故障与合规更新，按影响租户与区域投递。',
  },
  {
    icon: <HeartOutlined />,
    title: '工单与支持',
    copy: '接入、计费、故障、安全与产品咨询，按套餐 SLA 响应，支持会话限时授权。',
  },
  {
    icon: <MailOutlined />,
    title: '联系销售',
    copy: '带上业务场景与峰值流量，预约一场 45 分钟的产品与架构演示。',
  },
  {
    icon: <ArrowRightOutlined />,
    title: '申请试用',
    copy: '注册即获开发者版额度，5 分钟拿到第一笔决策结果。',
  },
];

const Support: React.FC = () => {
  return (
    <>
      <section className="page-hero" id="top">
        <span className="section-kicker">CUSTOMER SUCCESS</span>
        <h1>
          持续服务，
          <br />
          <em>不止于上线。</em>
        </h1>
        <p>
          帮助中心、服务状态、工单与支持会话，覆盖接入到运营的全周期。平台支持会话必须绑定工单、有效期与字段白名单，结束后自动回收。
        </p>
        <div className="hero-actions">
          <Link className="hero-primary" to="/trial">
            申请试用 <ArrowRightOutlined />
          </Link>
          <Link className="hero-secondary" to="/docs">
            查看文档
          </Link>
        </div>
      </section>

      <section className="landing-section product-section">
        <div className="section-heading">
          <div>
            <span className="section-kicker">CHANNELS / 01</span>
            <h2>服务通道总览。</h2>
          </div>
          <p>双层 SLA：平台 SLA 关注 API 可用性、发布成功率与账单准确性；租户 SLA 关注自有决策可用性与对接成功率。</p>
        </div>
        <div className="support-grid">
          {channels.map((item) => (
            <article className="support-card" key={item.title}>
              <div className="support-icon">{item.icon}</div>
              <h3>{item.title}</h3>
              <p>{item.copy}</p>
              {item.status ? (
                <span className="status-pill">
                  <i /> 所有系统运行正常
                </span>
              ) : (
                <span className="status-pill status-placeholder">
                  <i /> 占位
                </span>
              )}
            </article>
          ))}
        </div>
      </section>

      <section className="landing-section security-section">
        <div className="section-heading">
          <div>
            <span className="section-kicker">SUPPORT MODEL / 02</span>
            <h2>支持不是越权管理员直通。</h2>
          </div>
          <p>
            支持行为必须有工单绑定、有效期、访问字段白名单、全量审计与数据脱敏，结束后自动回收敏感字段访问与导出能力。
          </p>
        </div>
        <div className="security-grid">
          <article>
            <span>01</span>
            <h3>工单绑定</h3>
            <p>支持会话前必须绑定工单与字段白名单，无工单不开启敏感访问。</p>
          </article>
          <article>
            <span>02</span>
            <h3>限时授权</h3>
            <p>支持会话到期立即撤销，UI 与 API 均显式提示当前处于支持模式。</p>
          </article>
          <article>
            <span>03</span>
            <h3>全量审计</h3>
            <p>所有支持动作写入 support_session_id，进入审计链，无法改写。</p>
          </article>
          <article>
            <span>04</span>
            <h3>故障分级</h3>
            <p>P0 跨租户进入灾备，P1 单租户先隔离再回滚，P2 执行回放与补偿。</p>
          </article>
        </div>
      </section>

      <section className="contact-section" id="contact">
        <div className="contact-aura" aria-hidden="true" />
        <div className="contact-copy">
          <span className="section-kicker">TALK TO US</span>
          <h2>
            有问题，
            <br />
            先找我们聊聊。
          </h2>
          <p>工作日 1 个工作日内响应，按套餐 SLA 跟进。</p>
        </div>
        <div className="contact-action">
          <a className="contact-primary" href="mailto:hello@riskflow.cloud?subject=RiskFlow 咨询">
            发邮件咨询 <ArrowRightOutlined />
          </a>
          <Link className="contact-secondary" to="/trial">
            申请试用
          </Link>
        </div>
      </section>
    </>
  );
};

export default Support;
