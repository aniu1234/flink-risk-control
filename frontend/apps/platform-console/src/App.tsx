import { FormEvent, useCallback, useEffect, useMemo, useState } from 'react';
import { changeTenantLifecycle, clearSession, createTenant, getTenant, listTenants, login, readSession } from './api';
import type {
  CreateTenantInput,
  PlatformLoginRequest,
  PlatformSession,
  PlatformTenant,
  PlatformTenantPage,
} from './types';

const statusLabel: Record<string, string> = {
  PENDING: '待开通',
  TRIAL: '试用中',
  ACTIVE: '运行中',
  PAUSED: '已暂停',
  SUSPENDED: '已停用',
  RESTRICTED: '受限制',
  CLOSED: '已注销',
};

const initialTenant: CreateTenantInput = {
  tenantCode: '',
  tenantName: '',
  displayName: '',
  tenantType: 'ENTERPRISE',
  tenantTier: 'BASIC',
  isolationLevel: 'SHARED',
  industry: '',
  region: 'CN',
  timezone: 'Asia/Shanghai',
  contactName: '',
  contactEmail: '',
  contactPhone: '',
};

export default function App() {
  const [session, setSession] = useState<PlatformSession | null>(() => readSession());
  if (!session) return <Login onAuthenticated={setSession} />;
  return (
    <TenantCenter
      session={session}
      onLogout={() => {
        clearSession();
        setSession(null);
      }}
    />
  );
}

function Login({ onAuthenticated }: { onAuthenticated: (session: PlatformSession) => void }) {
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const [form, setForm] = useState<PlatformLoginRequest>({
    memberId: import.meta.env.VITE_RISKFLOW_MEMBER_ID || '',
    workspaceId: import.meta.env.VITE_RISKFLOW_WORKSPACE_ID || '',
    appId: import.meta.env.VITE_RISKFLOW_APP_ID || '',
    environment: import.meta.env.VITE_RISKFLOW_ENVIRONMENT_ID || '',
    identityProvider: import.meta.env.VITE_RISKFLOW_IDENTITY_PROVIDER || 'oidc',
    providerSubject: import.meta.env.VITE_RISKFLOW_PROVIDER_SUBJECT || '',
    identityAssertion: import.meta.env.VITE_RISKFLOW_IDENTITY_ASSERTION || '',
  });
  const submit = async (event: FormEvent) => {
    event.preventDefault();
    setBusy(true);
    setError('');
    try {
      onAuthenticated(await login(form));
    } catch (failure) {
      setError(failure instanceof Error ? failure.message : '登录失败');
    } finally {
      setBusy(false);
    }
  };
  const field = (key: keyof PlatformLoginRequest, label: string, secret = false) => (
    <label>
      <span>{label}</span>
      <input
        required
        type={secret ? 'password' : 'text'}
        value={form[key]}
        onChange={(event) => setForm({ ...form, [key]: event.target.value })}
      />
    </label>
  );
  return (
    <main className="login-page">
      <section className="login-intro">
        <p className="overline">RISKFLOW / PLATFORM CONTROL</p>
        <h1>
          平台秩序，
          <br />
          从租户边界开始。
        </h1>
        <p>独立于租户控制台的运营入口。跨租户操作由平台角色授权，每一次生命周期变更都进入工作流。</p>
        <div className="signal">
          <i /> PLATFORM IDENTITY REQUIRED
        </div>
      </section>
      <section className="login-card">
        <p className="overline">ADMIN SESSION / 01</p>
        <h2>进入平台租户中心</h2>
        <p className="muted">使用拥有平台角色的 RiskFlow 身份建立短期管理会话。</p>
        <form onSubmit={submit} className="login-form">
          <div className="form-grid">
            {field('memberId', '成员 ID')}
            {field('providerSubject', 'IdP Subject')}
            {field('workspaceId', '工作空间 ID')}
            {field('appId', '应用 ID')}
            {field('environment', '环境 ID')}
            {field('identityProvider', '身份提供方')}
          </div>
          {field('identityAssertion', '受信身份断言', true)}
          {error && <div className="error-banner">{error}</div>}
          <button className="primary wide" disabled={busy}>
            {busy ? '正在建立会话...' : '进入平台'}
          </button>
        </form>
      </section>
    </main>
  );
}

function TenantCenter({ session, onLogout }: { session: PlatformSession; onLogout: () => void }) {
  const [data, setData] = useState<PlatformTenantPage | null>(null);
  const [keyword, setKeyword] = useState('');
  const [status, setStatus] = useState('');
  const [page, setPage] = useState(1);
  const [selected, setSelected] = useState<PlatformTenant | null>(null);
  const [modal, setModal] = useState<'create' | 'lifecycle' | null>(null);
  const [operation, setOperation] = useState('PAUSE');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const load = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      setData(await listTenants(session, keyword, status, page));
    } catch (failure) {
      const message = failure instanceof Error ? failure.message : '加载失败';
      setError(message);
      if (message.includes('401')) onLogout();
    } finally {
      setLoading(false);
    }
  }, [keyword, onLogout, page, session, status]);

  useEffect(() => {
    void load();
  }, [load]);
  const totalPages = Math.max(1, Math.ceil((data?.total || 0) / 20));
  const healthy = (data?.statusCounts.ACTIVE || 0) + (data?.statusCounts.TRIAL || 0);
  const attention =
    (data?.statusCounts.PAUSED || 0) + (data?.statusCounts.SUSPENDED || 0) + (data?.statusCounts.RESTRICTED || 0);
  const scope = useMemo(() => `${session.userId.slice(0, 12)}... / GLOBAL`, [session.userId]);

  const openTenant = async (tenantId: string) => {
    try {
      setSelected(await getTenant(session, tenantId));
    } catch (failure) {
      setError(failure instanceof Error ? failure.message : '租户详情加载失败');
    }
  };
  const startLifecycle = (tenant: PlatformTenant, next: string) => {
    setSelected(tenant);
    setOperation(next);
    setModal('lifecycle');
  };

  return (
    <div className="platform-shell">
      <aside className="rail">
        <div className="brand">
          <b>R</b>
          <span>
            RISKFLOW<small>PLATFORM</small>
          </span>
        </div>
        <nav aria-label="平台导航">
          <button className="active">
            <span>01</span>租户中心
          </button>
          <button disabled>
            <span>02</span>套餐与配额
          </button>
          <button disabled>
            <span>03</span>平台审计
          </button>
        </nav>
        <div className="rail-foot">
          <i /> CONTROL PLANE ONLINE
        </div>
      </aside>
      <main className="workspace">
        <header className="topbar">
          <div>
            <p className="overline">PLATFORM TENANT DIRECTORY</p>
            <strong>{scope}</strong>
          </div>
          <button className="ghost" onClick={onLogout}>
            退出会话
          </button>
        </header>
        <div className="content">
          <section className="hero">
            <div>
              <p className="overline">TENANT OPERATIONS / LIVE</p>
              <h1>平台租户中心</h1>
              <p>统一查看租户健康度、资源规模与生命周期状态。</p>
            </div>
            <button className="primary" onClick={() => setModal('create')}>
              新建租户
            </button>
          </section>
          <section className="metrics">
            <Metric index="A" label="租户总数" value={data?.total || 0} hint="已纳入平台目录" />
            <Metric index="B" label="正常服务" value={healthy} hint="ACTIVE + TRIAL" />
            <Metric index="C" label="需要关注" value={attention} hint="暂停、停用或受限" accent />
            <Metric index="D" label="待开通" value={data?.statusCounts.PENDING || 0} hint="等待完成入驻" />
          </section>
          <section className="directory">
            <div className="directory-head">
              <div>
                <p className="overline">DIRECTORY / TENANTS</p>
                <h2>租户目录</h2>
              </div>
              <div className="filters">
                <input
                  aria-label="搜索租户"
                  placeholder="搜索名称或编码"
                  value={keyword}
                  onChange={(event) => {
                    setKeyword(event.target.value);
                    setPage(1);
                  }}
                />
                <select
                  aria-label="租户状态"
                  value={status}
                  onChange={(event) => {
                    setStatus(event.target.value);
                    setPage(1);
                  }}
                >
                  <option value="">全部状态</option>
                  {Object.entries(statusLabel).map(([value, label]) => (
                    <option key={value} value={value}>
                      {label}
                    </option>
                  ))}
                </select>
              </div>
            </div>
            {error && <div className="error-banner">{error}</div>}
            <div className="table-wrap">
              <table>
                <thead>
                  <tr>
                    <th>租户</th>
                    <th>等级 / 隔离</th>
                    <th>资源</th>
                    <th>状态</th>
                    <th>创建时间</th>
                    <th />
                  </tr>
                </thead>
                <tbody>
                  {data?.items.map((tenant) => (
                    <tr key={tenant.tenantId}>
                      <td>
                        <button className="tenant-link" onClick={() => void openTenant(tenant.tenantId)}>
                          <strong>{tenant.displayName}</strong>
                          <small>
                            {tenant.tenantCode} · {tenant.tenantId}
                          </small>
                        </button>
                      </td>
                      <td>
                        <strong>{tenant.tenantTier}</strong>
                        <small>{tenant.isolationLevel}</small>
                      </td>
                      <td>
                        <strong>{tenant.applicationCount} 应用</strong>
                        <small>
                          {tenant.workspaceCount} 工作空间 · {tenant.memberCount} 成员
                        </small>
                      </td>
                      <td>
                        <Status value={tenant.status} />
                      </td>
                      <td>{formatDate(tenant.createdAt)}</td>
                      <td>
                        <button
                          className="arrow"
                          aria-label={`查看 ${tenant.displayName}`}
                          onClick={() => void openTenant(tenant.tenantId)}
                        >
                          →
                        </button>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
              {loading && <div className="loading">正在同步平台租户目录...</div>}
              {!loading && !data?.items.length && <div className="empty">没有匹配的租户</div>}
            </div>
            <footer className="pagination">
              <span>
                第 {page} / {totalPages} 页，共 {data?.total || 0} 个租户
              </span>
              <div>
                <button disabled={page <= 1} onClick={() => setPage(page - 1)}>
                  上一页
                </button>
                <button disabled={page >= totalPages} onClick={() => setPage(page + 1)}>
                  下一页
                </button>
              </div>
            </footer>
          </section>
        </div>
      </main>
      {selected && <TenantDrawer tenant={selected} onClose={() => setSelected(null)} onLifecycle={startLifecycle} />}
      {modal === 'create' && (
        <CreateModal
          session={session}
          onClose={() => setModal(null)}
          onDone={() => {
            setModal(null);
            void load();
          }}
        />
      )}
      {modal === 'lifecycle' && selected && (
        <LifecycleModal
          session={session}
          tenant={selected}
          operation={operation}
          onClose={() => setModal(null)}
          onDone={() => {
            setModal(null);
            setSelected(null);
            void load();
          }}
        />
      )}
    </div>
  );
}

function Metric({
  index,
  label,
  value,
  hint,
  accent = false,
}: {
  index: string;
  label: string;
  value: number;
  hint: string;
  accent?: boolean;
}) {
  return (
    <article className={`metric ${accent ? 'attention' : ''}`}>
      <span>{index}</span>
      <p>{label}</p>
      <strong>{value.toLocaleString()}</strong>
      <small>{hint}</small>
    </article>
  );
}

function Status({ value }: { value: string }) {
  return (
    <span className={`status status-${value.toLowerCase()}`}>
      <i />
      {statusLabel[value] || value}
    </span>
  );
}

function TenantDrawer({
  tenant,
  onClose,
  onLifecycle,
}: {
  tenant: PlatformTenant;
  onClose: () => void;
  onLifecycle: (tenant: PlatformTenant, operation: string) => void;
}) {
  const operations: Array<[string, string]> = [];
  if (['ACTIVE', 'TRIAL'].includes(tenant.status)) operations.push(['PAUSE', '暂停服务'], ['SUSPEND', '停用租户']);
  if (tenant.status === 'PAUSED') operations.push(['RESUME', '恢复服务'], ['SUSPEND', '停用租户']);
  if (['SUSPENDED', 'RESTRICTED'].includes(tenant.status)) operations.push(['RESUME', '恢复服务']);
  return (
    <div
      className="overlay"
      onMouseDown={(event) => {
        if (event.target === event.currentTarget) onClose();
      }}
    >
      <aside className="drawer">
        <button className="close" onClick={onClose}>
          关闭
        </button>
        <p className="overline">TENANT PROFILE</p>
        <h2>{tenant.displayName}</h2>
        <p className="mono">{tenant.tenantId}</p>
        <Status value={tenant.status} />
        <div className="resource-strip">
          <b>
            {tenant.workspaceCount}
            <small>工作空间</small>
          </b>
          <b>
            {tenant.applicationCount}
            <small>应用</small>
          </b>
          <b>
            {tenant.environmentCount}
            <small>环境</small>
          </b>
          <b>
            {tenant.memberCount}
            <small>成员</small>
          </b>
        </div>
        <dl>
          <div>
            <dt>租户编码</dt>
            <dd>{tenant.tenantCode}</dd>
          </div>
          <div>
            <dt>类型</dt>
            <dd>{tenant.tenantType}</dd>
          </div>
          <div>
            <dt>等级</dt>
            <dd>{tenant.tenantTier}</dd>
          </div>
          <div>
            <dt>隔离级别</dt>
            <dd>{tenant.isolationLevel}</dd>
          </div>
          <div>
            <dt>区域</dt>
            <dd>
              {tenant.region} / {tenant.timezone}
            </dd>
          </div>
          <div>
            <dt>行业</dt>
            <dd>{tenant.industry || '未设置'}</dd>
          </div>
          <div>
            <dt>联系人</dt>
            <dd>{tenant.contactName || '未设置'}</dd>
          </div>
          <div>
            <dt>联系邮箱</dt>
            <dd>{tenant.contactEmail || '未设置'}</dd>
          </div>
          <div>
            <dt>创建时间</dt>
            <dd>{formatDate(tenant.createdAt)}</dd>
          </div>
          <div>
            <dt>最近更新</dt>
            <dd>{formatDate(tenant.updatedAt)}</dd>
          </div>
        </dl>
        <div className="drawer-actions">
          {operations.map(([code, label]) => (
            <button
              key={code}
              className={code === 'SUSPEND' ? 'danger' : 'secondary'}
              onClick={() => onLifecycle(tenant, code)}
            >
              {label}
            </button>
          ))}
        </div>
      </aside>
    </div>
  );
}

function CreateModal({
  session,
  onClose,
  onDone,
}: {
  session: PlatformSession;
  onClose: () => void;
  onDone: () => void;
}) {
  const [form, setForm] = useState(initialTenant);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const submit = async (event: FormEvent) => {
    event.preventDefault();
    setBusy(true);
    setError('');
    try {
      await createTenant(session, form);
      onDone();
    } catch (failure) {
      setError(failure instanceof Error ? failure.message : '创建失败');
    } finally {
      setBusy(false);
    }
  };
  const input = (key: keyof CreateTenantInput, label: string, required = false) => (
    <label>
      <span>{label}</span>
      <input
        required={required}
        value={form[key]}
        onChange={(event) => setForm({ ...form, [key]: event.target.value })}
      />
    </label>
  );
  return (
    <Modal title="创建平台租户" onClose={onClose}>
      <form onSubmit={submit} className="modal-form">
        <div className="form-grid">
          {input('tenantCode', '租户编码', true)}
          {input('tenantName', '租户名称', true)}
          {input('displayName', '展示名称')}
          {input('industry', '行业')}
          {input('contactName', '联系人')}
          {input('contactEmail', '联系邮箱')}
        </div>
        <div className="form-grid">
          <label>
            <span>租户等级</span>
            <select value={form.tenantTier} onChange={(event) => setForm({ ...form, tenantTier: event.target.value })}>
              <option>BASIC</option>
              <option>PRO</option>
              <option>GOLD</option>
              <option>CUSTOM</option>
            </select>
          </label>
          <label>
            <span>隔离级别</span>
            <select
              value={form.isolationLevel}
              onChange={(event) => setForm({ ...form, isolationLevel: event.target.value })}
            >
              <option>SHARED</option>
              <option>ENHANCED</option>
              <option>DEDICATED</option>
            </select>
          </label>
        </div>
        {error && <div className="error-banner">{error}</div>}
        <div className="modal-actions">
          <button type="button" className="ghost" onClick={onClose}>
            取消
          </button>
          <button className="primary" disabled={busy}>
            {busy ? '创建中...' : '创建租户'}
          </button>
        </div>
      </form>
    </Modal>
  );
}

function LifecycleModal({
  session,
  tenant,
  operation,
  onClose,
  onDone,
}: {
  session: PlatformSession;
  tenant: PlatformTenant;
  operation: string;
  onClose: () => void;
  onDone: () => void;
}) {
  const [reason, setReason] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const submit = async (event: FormEvent) => {
    event.preventDefault();
    setBusy(true);
    setError('');
    try {
      await changeTenantLifecycle(session, tenant.tenantId, operation, reason);
      onDone();
    } catch (failure) {
      setError(failure instanceof Error ? failure.message : '操作失败');
    } finally {
      setBusy(false);
    }
  };
  return (
    <Modal
      title={`${operation === 'RESUME' ? '恢复' : operation === 'PAUSE' ? '暂停' : '停用'} ${tenant.displayName}`}
      onClose={onClose}
    >
      <form onSubmit={submit} className="modal-form">
        <p className="muted">操作将进入租户生命周期工作流，由任务协调资源冻结或恢复。</p>
        <label>
          <span>操作原因</span>
          <textarea
            required
            maxLength={255}
            value={reason}
            onChange={(event) => setReason(event.target.value)}
            placeholder="请填写可审计的业务原因"
          />
        </label>
        {error && <div className="error-banner">{error}</div>}
        <div className="modal-actions">
          <button type="button" className="ghost" onClick={onClose}>
            取消
          </button>
          <button className={operation === 'SUSPEND' ? 'danger' : 'primary'} disabled={busy}>
            {busy ? '提交中...' : '确认提交'}
          </button>
        </div>
      </form>
    </Modal>
  );
}

function Modal({ title, onClose, children }: { title: string; onClose: () => void; children: React.ReactNode }) {
  return (
    <div
      className="overlay modal-overlay"
      onMouseDown={(event) => {
        if (event.target === event.currentTarget) onClose();
      }}
    >
      <section className="modal">
        <button className="close" onClick={onClose}>
          关闭
        </button>
        <p className="overline">PLATFORM ACTION</p>
        <h2>{title}</h2>
        {children}
      </section>
    </div>
  );
}
function formatDate(value: string) {
  return new Intl.DateTimeFormat('zh-CN', { dateStyle: 'medium', timeStyle: 'short' }).format(new Date(value));
}
