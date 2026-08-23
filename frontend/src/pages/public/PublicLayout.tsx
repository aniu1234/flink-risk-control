import { useEffect, useState } from 'react';
import { Link, NavLink, Outlet, useLocation } from 'react-router-dom';
import { ArrowRightOutlined, CloseOutlined, MenuOutlined, SafetyCertificateFilled } from '@ant-design/icons';
import { publicNav, publicFooterNav } from './publicNav';
// 复用 Landing 已有的视觉令牌与区块样式，新增门户相关样式补充在 public.css
import '@/pages/Landing/index.css';
import './public.css';

export default function PublicLayout() {
  const [mobileOpen, setMobileOpen] = useState(false);
  const location = useLocation();

  // 路由切换时收起移动端菜单并回到顶部
  useEffect(() => {
    setMobileOpen(false);
    window.scrollTo({ top: 0, behavior: 'instant' as ScrollBehavior });
  }, [location.pathname]);

  const navClass = ({ isActive }: { isActive: boolean }) => (isActive ? 'active' : undefined);

  return (
    <div className="landing-shell">
      <header className="landing-nav">
        <Link className="landing-brand" to="/" aria-label="RiskFlow 首页">
          <span className="landing-brand-mark">
            <SafetyCertificateFilled />
          </span>
          <span className="landing-brand-copy">
            <strong>RISKFLOW</strong>
            <small>REAL-TIME RISK OS</small>
          </span>
        </Link>

        <nav className="landing-nav-links" aria-label="官网主导航">
          {publicNav.map((item) => (
            <NavLink key={item.to} to={item.to} className={navClass}>
              {item.label}
            </NavLink>
          ))}
        </nav>

        <div className="landing-nav-cta">
          <Link className="landing-trial-link" to="/trial">
            申请试用 <ArrowRightOutlined />
          </Link>
          <Link className="landing-console-link" to="/console">
            <span>进入控制台</span> <ArrowRightOutlined />
          </Link>
          <button
            type="button"
            className="landing-nav-trigger"
            aria-label={mobileOpen ? '关闭菜单' : '打开菜单'}
            aria-expanded={mobileOpen}
            onClick={() => setMobileOpen((v) => !v)}
          >
            {mobileOpen ? <CloseOutlined /> : <MenuOutlined />}
          </button>
        </div>
      </header>

      {mobileOpen && (
        <nav className="landing-mobile-nav" aria-label="移动端导航">
          <NavLink to="/" end className={navClass}>
            首页
          </NavLink>
          {publicNav.map((item) => (
            <NavLink key={item.to} to={item.to} className={navClass}>
              {item.label}
            </NavLink>
          ))}
          <NavLink to="/support" className={navClass}>
            客户服务
          </NavLink>
          <NavLink to="/legal" className={navClass}>
            法务
          </NavLink>
          <Link to="/trial" className="mobile-cta">
            申请试用 <ArrowRightOutlined />
          </Link>
          <Link to="/console" className="mobile-cta ghost">
            进入控制台
          </Link>
        </nav>
      )}

      <main className="public-main">
        <Outlet />
      </main>

      <footer className="landing-footer">
        <div className="footer-brand">
          <Link className="landing-brand" to="/">
            <span className="landing-brand-mark">
              <SafetyCertificateFilled />
            </span>
            <span className="landing-brand-copy">
              <strong>RISKFLOW</strong>
              <small>REAL-TIME RISK OS</small>
            </span>
          </Link>
          <p>面向关键业务的实时智能风控平台。</p>
        </div>
        <div className="footer-links">
          {publicFooterNav.map((group) => (
            <div key={group.title}>
              <strong>{group.title}</strong>
              {group.links.map(([label, to]) => (
                <Link key={`${group.title}-${label}`} to={to}>
                  {label}
                </Link>
              ))}
            </div>
          ))}
        </div>
        <div className="footer-bottom">
          <span>© 2026 RiskFlow. Built for real-time decisions.</span>
          <span>
            <Link to="/legal">Privacy</Link> · <Link to="/legal">Terms</Link> · <Link to="/architecture">Security</Link>
          </span>
        </div>
      </footer>
    </div>
  );
}
