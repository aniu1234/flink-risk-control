import { Link } from 'react-router-dom';
import { ArrowRightOutlined } from '@ant-design/icons';

const sections = [
  { id: 'privacy', label: '隐私政策' },
  { id: 'terms', label: '服务条款' },
  { id: 'dpa', label: '数据处理协议' },
  { id: 'security', label: '安全说明' },
];

const Legal: React.FC = () => {
  return (
    <>
      <section className="page-hero" id="top">
        <span className="section-kicker">LEGAL</span>
        <h1>
          合规先行，
          <br />
          <em>边界清晰。</em>
        </h1>
        <p>
          本页汇总 RiskFlow
          隐私政策、服务条款、数据处理协议与安全说明。正式商务条款以签署合同为准；如需获取可签署版本，请通过客户服务联系。
        </p>
        <p className="legal-updated legal-updated-hero">最后更新：2026-08 · 版本 v1.0</p>
      </section>

      <section className="landing-section product-section">
        <div className="legal-layout">
          <nav className="legal-side" aria-label="法务目录">
            {sections.map((s) => (
              <a key={s.id} href={`#${s.id}`}>
                {s.label}
              </a>
            ))}
          </nav>

          <div className="legal-body">
            <div className="legal-section" id="privacy">
              <h2>隐私政策</h2>
              <p>
                RiskFlow
                仅处理客户为风控目的而接入的业务事件与决策上下文。平台不将租户业务数据用于跨租户建模或对外出售。敏感字段（如完整手机号、身份证号、原始
                payload）在日志中不输出，并按租户配置进行脱敏与保留周期控制。
              </p>
              <ul>
                <li>数据按租户、应用、环境四级作用域隔离存储与访问。</li>
                <li>风险明细默认在线保留 180 天，审计保留至少 1 年，合规场景可延长。</li>
                <li>租户注销后进入数据清理周期，支持法务保留与删除策略。</li>
              </ul>
            </div>

            <div className="legal-section" id="terms">
              <h2>服务条款</h2>
              <p>
                服务以 SaaS 形式提供，按套餐约定的事件量、策略规模、数据保留与服务等级交付。生产环境禁止自动建
                Topic、自动改表与应用启动时执行不可逆迁移；所有生产变更可校验、可审批、可审计、可回滚。
              </p>
              <ul>
                <li>套餐超额可按量扩展或升级，续费失败将触发租户状态机。</li>
                <li>平台保留在严重违规或安全事件下强制暂停租户的权利。</li>
                <li>破坏性 API 变更走弃用计划并提前通知。</li>
              </ul>
            </div>

            <div className="legal-section" id="dpa">
              <h2>数据处理协议</h2>
              <p>
                平台作为数据处理者，仅按客户指令处理数据。所有密钥由 Secret Manager/KMS
                管理，不进入代码、镜像与配置仓库。跨组件一致性使用
                Outbox、回执与幂等补偿，判定事实、审计与用量账本采用追加写。
              </p>
              <ul>
                <li>计量口径以不可变用量账本为准，内部重试不产生额外计量账目。</li>
                <li>支持会话访问字段白名单，结束后自动回收。</li>
                <li>数据迁移必须同时提供正向迁移、回滚说明与数据兼容策略。</li>
              </ul>
            </div>

            <div className="legal-section" id="security">
              <h2>安全说明</h2>
              <p>
                租户上下文只能由可信认证边界生成，并贯穿 SQL、Redis、Kafka、Flink 与对象存储。标准租户共享
                Schema，增强/专属租户通过 ResourceRoute
                迁移物理资源。跨租户数据泄露在接口、数据库、缓存、消息、日志、导出与监控全链路验证为零。
              </p>
              <ul>
                <li>传输与存储加密；高危操作必须二次认证或双人审批。</li>
                <li>所有请求、事件与事实必须携带 tenantId、workspaceId、appId、environment 与 eventId/decisionId。</li>
                <li>越权、密钥、隔离与异常导出进入安全中心分级处置。</li>
              </ul>
            </div>
          </div>
        </div>
      </section>

      <section className="contact-section" id="contact">
        <div className="contact-aura" aria-hidden="true" />
        <div className="contact-copy">
          <span className="section-kicker">SIGNED VERSION</span>
          <h2>需要可签署的版本？</h2>
          <p>联系客户服务获取与合同对齐的法务文档。</p>
        </div>
        <div className="contact-action">
          <Link className="contact-primary" to="/support">
            联系客户服务 <ArrowRightOutlined />
          </Link>
          <Link className="contact-secondary" to="/architecture">
            查看安全架构
          </Link>
        </div>
      </section>
    </>
  );
};

export default Legal;
