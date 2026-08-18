import {
  AppstoreOutlined, CloudUploadOutlined, LogoutOutlined, MenuOutlined,
  SafetyCertificateOutlined, SettingOutlined, UserOutlined,
} from '@ant-design/icons';
import { Button, Cascader, Drawer, Dropdown, Empty, Layout, Menu, Spin, Tag, Typography, message, type MenuProps } from 'antd';
import { lazy, Suspense, useMemo, useState, type ReactNode } from 'react';
import { BrowserRouter, Navigate, Route, Routes, useLocation, useNavigate } from 'react-router-dom';
import { AuthProvider, useAuth } from './AuthContext';
import { ScopeProvider } from './ScopeContext';
import type { ScopeSelection, ServerMenu } from '@/types/auth';
import '@/App.css';
import '@/styles/auth-shell.css';

const Landing = lazy(() => import('@/pages/Landing'));
const LoginPage = lazy(() => import('@/pages/Auth/Login'));
const Overview = lazy(() => import('@/pages/Overview'));
const Strategies = lazy(() => import('@/pages/Strategies'));
const StrategyDetail = lazy(() => import('@/pages/Strategies/Detail'));
const Releases = lazy(() => import('@/pages/Releases'));

const { Header, Content, Sider } = Layout;
const { Text } = Typography;

export default function RootApp() {
  return <BrowserRouter><AuthProvider><Suspense fallback={<SessionSplash label="正在加载应用模块" />}><Routes>
    <Route path="/" element={<Landing />} />
    <Route path="/login" element={<LoginPage />} />
    <Route path="/console/*" element={<ProtectedConsole />} />
    <Route path="*" element={<Navigate to="/" replace />} />
  </Routes></Suspense></AuthProvider></BrowserRouter>;
}

function ProtectedConsole() {
  const { status } = useAuth();
  const location = useLocation();
  if (status === 'booting') return <SessionSplash label="正在恢复安全会话" />;
  if (status === 'anonymous') return <Navigate to={`/login?redirect=${encodeURIComponent(location.pathname)}`} replace />;
  return <ScopeProvider><ConsoleFrame /></ScopeProvider>;
}

function ConsoleFrame() {
  const { session, scopes, access, status, switchScope, logout } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [mobileOpen, setMobileOpen] = useState(false);
  const menus = useMemo(() => [...(access?.menus || [])].sort((a, b) => a.order - b.order), [access]);
  const firstPath = menus[0]?.path || '/console/no-access';
  const selected = menus.find((item) => location.pathname.startsWith(item.path))?.key;
  const scopeValue = session ? [session.tenantId, session.workspaceId, session.appId, session.environment] : [];
  const options = (scopes?.tenants || []).map((tenant) => ({
    value: tenant.tenantId, label: tenant.tenantName,
    children: tenant.workspaces.map((workspace) => ({
      value: workspace.workspaceId, label: workspace.workspaceName,
      children: workspace.applications.map((app) => ({
        value: app.appId, label: app.appName,
        children: app.environments.map((environment) => ({
          value: environment.environmentId,
          label: `${environment.environment.toUpperCase()} · ${environment.status}`,
        })),
      })),
    })),
  }));
  const menuItems: MenuProps['items'] = menus.map((item) => ({
    key: item.key, icon: menuIcon(item), label: item.label,
    onClick: () => { navigate(item.path); setMobileOpen(false); },
  }));

  const changeScope = async (values: (string | number)[]) => {
    if (values.length !== 4) return;
    const target: ScopeSelection = {
      tenantId: String(values[0]), workspaceId: String(values[1]),
      appId: String(values[2]), environmentId: String(values[3]),
    };
    try { await switchScope(target); navigate('/console', { replace: true }); }
    catch (error) { message.error(error instanceof Error ? error.message : '作用域切换失败'); }
  };

  const navigation = <>
    <div className="brand-mark" onClick={() => navigate(firstPath)}>
      <span><SafetyCertificateOutlined /></span><div><strong>RISKFLOW</strong><small>CONTROL PLANE</small></div>
    </div>
    <Text className="menu-label">SERVER NAVIGATION</Text>
    <Menu mode="inline" selectedKeys={selected ? [selected] : []} items={menuItems} />
    <div className="sider-foot"><Text>{access?.allowedPermissions.length || 0} PERMISSIONS</Text><i className="live-dot" /></div>
  </>;

  if (status === 'switching') return <SessionSplash label="正在切换可信作用域" />;
  return <Layout className="app-shell">
    <Sider className="console-sider" width={244} breakpoint="lg" collapsedWidth={0} trigger={null}>{navigation}</Sider>
    <Drawer placement="left" width={280} open={mobileOpen} onClose={() => setMobileOpen(false)} styles={{ body: { padding: 0, background: '#17201d' } }}>{navigation}</Drawer>
    <Layout>
      <Header className="console-header">
        <Button className="mobile-menu-trigger" type="text" icon={<MenuOutlined />} onClick={() => setMobileOpen(true)} />
        <div className="scope-pill">
          <i className="scope-state ready" /><div><small>TRUSTED SCOPE</small>
          <Cascader options={options} value={scopeValue} allowClear={false}
            onChange={(value) => void changeScope(value as (string | number)[])}
            displayRender={(labels) => labels.join(' / ')} /></div><Tag color="green">BOUND</Tag>
        </div>
        <Dropdown menu={{ items: [
          { key: 'identity', icon: <UserOutlined />, label: session?.userId || 'Current user', disabled: true },
          { key: 'settings', icon: <SettingOutlined />, label: '身份与权限', disabled: true },
          { type: 'divider' },
          { key: 'logout', icon: <LogoutOutlined />, label: '退出会话', danger: true, onClick: () => void logout() },
        ] }}><button className="avatar" aria-label="用户菜单">{(session?.userId || 'RF').slice(0, 2).toUpperCase()}</button></Dropdown>
      </Header>
      <Content className="console-content">
        {menus.length === 0 ? <NoAccess /> : <Suspense fallback={<SessionSplash label="正在加载控制台模块" />}><Routes>
          <Route index element={firstPath === '/console' ? <Overview /> : <Navigate to={firstPath.replace('/console/', '')} replace />} />
          {menus.some((item) => item.path === '/console/overview') && <Route path="overview" element={<Overview />} />}
          {menus.some((item) => item.key === 'strategy') && <Route path="strategies" element={<Strategies />} />}
          {menus.some((item) => item.key === 'strategy') && <Route path="strategies/:ruleSetId" element={<StrategyDetail />} />}
          {menus.some((item) => item.key === 'release') && <Route path="releases" element={<Releases />} />}
          <Route path="*" element={<Navigate to={firstPath} replace />} />
        </Routes></Suspense>}
      </Content>
    </Layout>
  </Layout>;
}

function menuIcon(menu: ServerMenu): ReactNode {
  if (menu.icon === 'cloud-upload') return <CloudUploadOutlined />;
  return <AppstoreOutlined />;
}

function SessionSplash({ label }: { label: string }) {
  return <div className="session-splash"><SafetyCertificateOutlined /><Spin /><Text>{label}</Text></div>;
}

function NoAccess() {
  return <div className="no-access"><Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description="当前作用域没有可用菜单" /><Text type="secondary">请联系租户管理员分配权限，DENY 规则会覆盖 ALLOW。</Text></div>;
}
