import { AppstoreOutlined, BellOutlined, CloudUploadOutlined, DatabaseOutlined, MenuFoldOutlined, MenuUnfoldOutlined, SafetyCertificateOutlined, SettingOutlined, ThunderboltFilled } from '@ant-design/icons';
import { Button, Drawer, Grid, Input, Layout, Menu, Space, Tag, Typography } from 'antd';
import { useState } from 'react';
import { BrowserRouter, Navigate, Outlet, Route, Routes, useLocation, useNavigate } from 'react-router-dom';
import { ScopeProvider, useScope } from '@/app/ScopeContext';
import Overview from '@/pages/Overview';
import Releases from '@/pages/Releases';
import Strategies from '@/pages/Strategies';
import StrategyDetail from '@/pages/Strategies/Detail';
import './App.css';
import '@/styles/workbench.css';
const { Header, Sider, Content } = Layout;
const { Text } = Typography;
const menus = [
  { key: '/console', icon: <AppstoreOutlined />, label: '运行概览' },
  { key: '/console/strategies', icon: <SafetyCertificateOutlined />, label: '策略中心' },
  { key: '/console/releases', icon: <CloudUploadOutlined />, label: '发布中心' },
  { key: '/console/risk-ops', icon: <DatabaseOutlined />, label: '风险运营', disabled: true },
];

function ScopeEditor({ close }: { close: () => void }) {
  const { scope, updateScope } = useScope();
  return <div className="scope-editor">{([['tenantId', '租户 ID'], ['workspaceId', '工作空间 ID'], ['appId', '应用 ID'], ['environmentId', '环境 ID']] as const).map(([key, label]) => <label key={key}><span>{label}</span><Input value={scope[key]} placeholder={label} onChange={(e) => updateScope({ [key]: e.target.value })} /></label>)}<Button type="primary" block onClick={close}>应用上下文</Button></div>;
}

function ConsoleLayout() {
  const navigate = useNavigate(); const location = useLocation(); const mobile = !Grid.useBreakpoint().lg;
  const [collapsed, setCollapsed] = useState(false); const [scopeOpen, setScopeOpen] = useState(false);
  const { scope, ready } = useScope();
  const selected = menus.find((item) => item.key === '/console' ? location.pathname === '/console' : location.pathname.startsWith(item.key))?.key || '/console';
  return <Layout className="app-shell">
    {!mobile && <Sider width={248} collapsedWidth={80} collapsed={collapsed} className="console-sider" trigger={null}><div className="brand-mark" onClick={() => navigate('/console')}><span><ThunderboltFilled /></span>{!collapsed && <div><strong>RISKFLOW</strong><small>CONTROL PLANE</small></div>}</div><Text className="menu-label">{collapsed ? '—' : 'WORKSPACE'}</Text><Menu mode="inline" selectedKeys={[selected]} items={menus} onClick={({ key }) => navigate(key)} /><div className="sider-foot">{!collapsed && <><span className="live-dot" /><Text>Control service connected</Text></>}<Button type="text" icon={collapsed ? <MenuUnfoldOutlined /> : <MenuFoldOutlined />} onClick={() => setCollapsed(!collapsed)} /></div></Sider>}
    <Layout><Header className="console-header">{mobile && <Button type="text" icon={<MenuUnfoldOutlined />} onClick={() => setScopeOpen(true)} />}<button className="scope-pill" onClick={() => setScopeOpen(true)}><span className={ready ? 'scope-state ready' : 'scope-state'} /><div><small>CURRENT SCOPE</small><strong>{ready ? `${scope.tenantId} / ${scope.appId}` : '配置工作上下文'}</strong></div><Tag color={scope.environmentId.toUpperCase().includes('PROD') ? 'red' : 'gold'}>{scope.environmentId || 'NO ENV'}</Tag></button><Space><Button type="text" icon={<BellOutlined />} /><Button type="text" icon={<SettingOutlined />} /><span className="avatar">RF</span></Space></Header><Content className="console-content"><Outlet /></Content></Layout>
    <Drawer title="工作上下文" open={scopeOpen} onClose={() => setScopeOpen(false)} width={mobile ? '92%' : 420}><ScopeEditor close={() => setScopeOpen(false)} /></Drawer>
  </Layout>;
}
export default function App() { return <ScopeProvider><BrowserRouter><Routes><Route path="/" element={<Navigate to="/console" replace />} /><Route path="/console" element={<ConsoleLayout />}><Route index element={<Overview />} /><Route path="strategies" element={<Strategies />} /><Route path="strategies/:ruleSetId" element={<StrategyDetail />} /><Route path="releases" element={<Releases />} /></Route><Route path="*" element={<Navigate to="/console" replace />} /></Routes></BrowserRouter></ScopeProvider>; }
