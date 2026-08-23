import { Link } from 'react-router-dom';
import {
  ApartmentOutlined,
  ApiOutlined,
  ArrowRightOutlined,
  CheckOutlined,
  DatabaseOutlined,
  LockOutlined,
  RadarChartOutlined,
  SafetyCertificateFilled,
  ThunderboltOutlined,
} from '@ant-design/icons';

const securityItems = [
  ['身份与权限', '平台与租户双域 RBAC；支持成员、角色、数据范围与高危操作复核。'],
  ['数据与密钥', '传输与存储加密；租户密钥、敏感字段脱敏和保留周期可独立配置。'],
  ['运行时隔离', '共享、增强隔离和专属资源池三种模式，按业务阶段平滑升级。'],
  ['审计与合规', '策略发布、权限变更、数据访问和人工处置全链路留痕，可检索、可导出。'],
];

const Architecture: React.FC = () => {
  return (
    <>
      <section className="page-hero" id="top">
        <span className="section-kicker">ARCHITECTURE &amp; SECURITY</span>
        <h1>
          一条风险链路，
          <br />
          <em>两套稳定平面。</em>
        </h1>
        <p>
          控制平面管理租户、成员、策略、版本与审计；数据平面专注事件摄取、实时计算和在线决策。配置变更不会直接干扰关键交易链路，控制面故障不打断已发布配置的运行。
        </p>
        <div className="hero-actions">
          <Link className="hero-primary" to="/trial">
            获取架构白皮书 <ArrowRightOutlined />
          </Link>
          <Link className="hero-secondary" to="/pricing">
            查看价格
          </Link>
        </div>
      </section>

      <section className="landing-section architecture-section">
        <div className="architecture-copy">
          <span className="section-kicker">ARCHITECTURE / 01</span>
          <h2>
            控制面与数据面，
            <br />
            独立部署、解耦演进。
          </h2>
          <p>
            控制面采用模块化单体，在线决策与 Flink 流式判定独立部署，共享规则快照和事实模型。跨进程接口使用
            OpenAPI、AsyncAPI 与 JSON Schema，禁止无版本 JSON 字符串协议。
          </p>
          <ul>
            <li>
              <CheckOutlined /> 发布前校验、仿真、灰度和快速回滚
            </li>
            <li>
              <CheckOutlined /> 策略快照与决策结果可完整追溯
            </li>
            <li>
              <CheckOutlined /> 流量、状态与资源按租户上下文路由
            </li>
          </ul>
          <Link className="hero-secondary" to="/product">
            查看产品能力 <ArrowRightOutlined />
          </Link>
        </div>

        <div className="architecture-visual" aria-label="RiskFlow 风控处理链路">
          <div className="plane-label">
            <span>DATA PLANE</span>
            <b>REAL-TIME</b>
          </div>
          <div className="architecture-flow">
            <div className="flow-node">
              <ApiOutlined />
              <span>01</span>
              <strong>事件接入</strong>
              <small>API · SDK · MQ</small>
            </div>
            <i />
            <div className="flow-node">
              <ApartmentOutlined />
              <span>02</span>
              <strong>租户路由</strong>
              <small>TENANT CONTEXT</small>
            </div>
            <i />
            <div className="flow-node active">
              <RadarChartOutlined />
              <span>03</span>
              <strong>实时计算</strong>
              <small>FLINK · CEP · FEATURE</small>
            </div>
            <i />
            <div className="flow-node">
              <ThunderboltOutlined />
              <span>04</span>
              <strong>在线决策</strong>
              <small>RULE · SCORE · MODEL</small>
            </div>
            <i />
            <div className="flow-node">
              <DatabaseOutlined />
              <span>05</span>
              <strong>结果闭环</strong>
              <small>CASE · AUDIT · BI</small>
            </div>
          </div>
          <div className="control-plane">
            <span>CONTROL PLANE</span>
            <div>
              <b>Tenant &amp; IAM</b>
              <b>Policy Studio</b>
              <b>Release Center</b>
              <b>Observability</b>
            </div>
          </div>
          <div className="architecture-metrics">
            <span>
              <small>EVENT INGEST</small>
              <strong>100K+</strong>
              <em>EPS / CLUSTER</em>
            </span>
            <span>
              <small>DECISION SLA</small>
              <strong>99.99%</strong>
              <em>ENTERPRISE</em>
            </span>
            <span>
              <small>TRACEABILITY</small>
              <strong>100%</strong>
              <em>SNAPSHOT LINKED</em>
            </span>
          </div>
        </div>
      </section>

      <section className="landing-section security-section" id="security">
        <div className="security-board">
          <div className="security-copy">
            <span className="section-kicker">SECURITY / 02</span>
            <h2>
              多租户不是字段，
              <br />
              而是系统边界。
            </h2>
            <p>
              RiskFlow
              从身份入口开始传播租户上下文，在每一层执行最小权限和数据边界，并为高敏业务提供更强的物理隔离选项。
            </p>
            <div className="security-stamp">
              <SafetyCertificateFilled />
              <span>
                <strong>ZERO TRUST CONTEXT</strong>
                <small>IDENTITY · POLICY · DATA · AUDIT</small>
              </span>
            </div>
          </div>
          <div className="isolation-stack" aria-label="租户隔离层级">
            <div>
              <span>01</span>
              <b>TENANT</b>
              <em>组织与合同边界</em>
            </div>
            <div>
              <span>02</span>
              <b>APPLICATION</b>
              <em>业务与密钥边界</em>
            </div>
            <div>
              <span>03</span>
              <b>ENVIRONMENT</b>
              <em>DEV / TEST / PROD</em>
            </div>
            <div>
              <span>04</span>
              <b>RESOURCE</b>
              <em>Topic · State · Storage</em>
            </div>
          </div>
        </div>
        <div className="security-grid">
          {securityItems.map(([title, copy], index) => (
            <article key={title}>
              <span>{String(index + 1).padStart(2, '0')}</span>
              <h3>{title}</h3>
              <p>{copy}</p>
            </article>
          ))}
        </div>
      </section>

      <section className="landing-section product-section">
        <div className="section-heading">
          <div>
            <span className="section-kicker">RELEASE / 03</span>
            <h2>不可变快照，PREPARE 到 ACTIVATE。</h2>
          </div>
          <p>
            规则发布走不可变运行档案与两阶段协议：平台下发 PREPARE，运行实例回 ACK 后再 ACTIVATE；检测到 expected 与
            actual 一致才标记发布成功，差异进入 RECONCILIATION 告警。
          </p>
        </div>
        <div className="capability-grid">
          <article className="capability-card">
            <div className="capability-card-top">
              <span className="capability-icon">
                <LockOutlined />
              </span>
              <em>01</em>
            </div>
            <h3>版本化快照</h3>
            <p>每次发布生成不可变运行档案，规则与配置版本可回溯、可对比、可回滚。</p>
            <span className="capability-meta">IMMUTABLE SNAPSHOT</span>
          </article>
          <article className="capability-card">
            <div className="capability-card-top">
              <span className="capability-icon">
                <CheckOutlined />
              </span>
              <em>02</em>
            </div>
            <h3>两阶段激活</h3>
            <p>PREPARE 准备、ACK 确认、ACTIVATE 生效，避免半发布导致的策略不一致。</p>
            <span className="capability-meta">PREPARE → ACTIVATE</span>
          </article>
          <article className="capability-card">
            <div className="capability-card-top">
              <span className="capability-icon">
                <RadarChartOutlined />
              </span>
              <em>03</em>
            </div>
            <h3>一致性对账</h3>
            <p>平台目标状态与运行实例状态对账，差异在 TTL 内修复并告警。</p>
            <span className="capability-meta">RECONCILIATION</span>
          </article>
          <article className="capability-card">
            <div className="capability-card-top">
              <span className="capability-icon">
                <ApartmentOutlined />
              </span>
              <em>04</em>
            </div>
            <h3>灰度与回滚</h3>
            <p>按租户或作用域灰度生效，失败可按版本逆序回滚到上一稳定快照。</p>
            <span className="capability-meta">CANARY &amp; ROLLBACK</span>
          </article>
        </div>
      </section>

      <section className="contact-section" id="contact">
        <div className="contact-aura" aria-hidden="true" />
        <div className="contact-copy">
          <span className="section-kicker">DEEP DIVE</span>
          <h2>想要一份完整架构白皮书？</h2>
          <p>包含数据面容错、多租户隔离矩阵与发布一致性方案。</p>
        </div>
        <div className="contact-action">
          <Link className="contact-primary" to="/trial">
            预约演示 <ArrowRightOutlined />
          </Link>
          <Link className="contact-secondary" to="/docs">
            查看技术文档
          </Link>
        </div>
      </section>
    </>
  );
};

export default Architecture;
