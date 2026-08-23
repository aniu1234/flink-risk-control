import { FormEvent, useCallback, useEffect, useMemo, useState } from 'react';
import {
  changeTenantLifecycle,
  clearSession,
  createPlanVersion,
  createTenant,
  getTenant,
  listPlanVersions,
  listTenantEntitlementOverrides,
  listTenants,
  login,
  readSession,
  upsertTenantEntitlementOverride,
} from './api';
import type {
  CreatePlanVersionInput,
  CreateTenantInput,
  PlatformLoginRequest,
  PlatformPlanVersion,
  PlatformSession,
  PlatformTenant,
  PlatformTenantPage,
  TenantEntitlementOverride,
  UpsertEntitlementOverrideInput,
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

const initialPlan: CreatePlanVersionInput = {
  planCode: '',
  planName: '',
  planVersion: '',
  billingCycle: 'MONTHLY',
  currency: 'CNY',
  limitType: 'HARD',
  versionReason: '',
};

const initialOverride: UpsertEntitlementOverrideInput = {
  entitlementCode: 'quota.decision.sync.monthly',
  scopeType: 'TENANT',
  limitType: 'HARD',
  changeReason: '',
};

function Login({ onAuthenticated }: { onAuthenticated: (session: PlatformSession) => void }) {
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const [form, setForm] = useState<PlatformLoginRequest>({
    memberId: import.meta.env.VITE_RISKFLOW_MEMBER_ID || '',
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
  const [section, setSection] = useState<'tenants' | 'entitlements'>('tenants');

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
          <button className={section === 'tenants' ? 'active' : ''} onClick={() => setSection('tenants')}>
            <span>01</span>租户中心
          </button>
          <button className={section === 'entitlements' ? 'active' : ''} onClick={() => setSection('entitlements')}>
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
            <p className="overline">
              {section === 'tenants' ? 'PLATFORM TENANT DIRECTORY' : 'PLATFORM ENTITLEMENT GOVERNANCE'}
            </p>
            <strong>{scope}</strong>
          </div>
          <button className="ghost" onClick={onLogout}>
            退出会话
          </button>
        </header>
        <div className="content">
          {section === 'tenants' ? (
            <>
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
            </>
          ) : (
            <EntitlementCenter session={session} tenants={data?.items || []} />
          )}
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

function EntitlementCenter({ session, tenants }: { session: PlatformSession; tenants: PlatformTenant[] }) {
  const [plans, setPlans] = useState<PlatformPlanVersion[]>([]);
  const [tenantId, setTenantId] = useState(tenants[0]?.tenantId || '');
  const [overrides, setOverrides] = useState<TenantEntitlementOverride[]>([]);
  const [modal, setModal] = useState<'plan' | 'override' | null>(null);
  const [planForm, setPlanForm] = useState(initialPlan);
  const [overrideForm, setOverrideForm] = useState(initialOverride);
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');

  const loadPlans = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      setPlans(await listPlanVersions(session));
    } catch (failure) {
      setError(failure instanceof Error ? failure.message : '套餐版本加载失败');
    } finally {
      setLoading(false);
    }
  }, [session]);

  const loadOverrides = useCallback(async () => {
    if (!tenantId) {
      setOverrides([]);
      return;
    }
    try {
      setOverrides(await listTenantEntitlementOverrides(session, tenantId));
    } catch (failure) {
      setError(failure instanceof Error ? failure.message : '租户权益加载失败');
    }
  }, [session, tenantId]);

  useEffect(() => {
    void loadPlans();
  }, [loadPlans]);
  useEffect(() => {
    if (!tenantId && tenants[0]) setTenantId(tenants[0].tenantId);
  }, [tenantId, tenants]);
  useEffect(() => {
    void loadOverrides();
  }, [loadOverrides]);

  const submitPlan = async (event: FormEvent) => {
    event.preventDefault();
    setBusy(true);
    setError('');
    try {
      await createPlanVersion(session, planForm);
      setPlanForm(initialPlan);
      setModal(null);
      await loadPlans();
    } catch (failure) {
      setError(failure instanceof Error ? failure.message : '套餐版本创建失败');
    } finally {
      setBusy(false);
    }
  };

  const submitOverride = async (event: FormEvent) => {
    event.preventDefault();
    if (!tenantId) return;
    setBusy(true);
    setError('');
    try {
      await upsertTenantEntitlementOverride(session, tenantId, overrideForm);
      setOverrideForm(initialOverride);
      setModal(null);
      await loadOverrides();
    } catch (failure) {
      setError(failure instanceof Error ? failure.message : '权益覆盖创建失败');
    } finally {
      setBusy(false);
    }
  };

  return (
    <>
      <section className="hero">
        <div>
          <p className="overline">ENTITLEMENTS / PLATFORM ONLY</p>
          <h1>套餐与配额治理</h1>
          <p>全局套餐与跨租户权益覆盖只在平台身份域执行，租户控制台仅查看生效结果。</p>
        </div>
        <button className="primary" onClick={() => setModal('plan')}>
          新建套餐版本
        </button>
      </section>
      <section className="metrics entitlement-metrics">
        <Metric index="A" label="套餐版本" value={plans.length} hint="不可变版本记录" />
        <Metric index="B" label="租户覆盖" value={overrides.length} hint="当前选择租户" />
        <Metric
          index="C"
          label="硬限额套餐"
          value={plans.filter((plan) => plan.limitType === 'HARD').length}
          hint="超额立即拒绝"
        />
        <Metric index="D" label="权限域" value={2} hint="READ + WRITE" />
      </section>
      {error && <div className="error-banner">{error}</div>}
      <div className="entitlement-grid">
        <section className="directory">
          <div className="directory-head">
            <div>
              <p className="overline">PLAN CATALOG</p>
              <h2>套餐版本目录</h2>
            </div>
          </div>
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>套餐 / 版本</th>
                  <th>周期</th>
                  <th>决策 / 事件</th>
                  <th>QPS</th>
                  <th>策略</th>
                  <th>生效时间</th>
                </tr>
              </thead>
              <tbody>
                {plans.map((plan) => (
                  <tr key={plan.planVersionId}>
                    <td>
                      <strong>{plan.planName}</strong>
                      <small>
                        {plan.planCode} / {plan.planVersion}
                      </small>
                    </td>
                    <td>{plan.billingCycle}</td>
                    <td>
                      {number(plan.includedDecisions)} / {number(plan.includedEvents)}
                    </td>
                    <td>{number(plan.maxQps)}</td>
                    <td>
                      <span className="status">
                        <i />
                        {plan.limitType || 'HARD'}
                      </span>
                    </td>
                    <td>{plan.effectiveFrom ? formatDate(plan.effectiveFrom) : '立即'}</td>
                  </tr>
                ))}
              </tbody>
            </table>
            {loading && <div className="loading">正在加载套餐版本...</div>}
            {!loading && !plans.length && <div className="empty">尚未创建套餐版本</div>}
          </div>
        </section>
        <section className="directory override-panel">
          <div className="directory-head">
            <div>
              <p className="overline">TENANT OVERRIDE</p>
              <h2>租户权益覆盖</h2>
            </div>
            <button className="secondary" disabled={!tenantId} onClick={() => setModal('override')}>
              新增覆盖
            </button>
          </div>
          <label className="tenant-select">
            <span>目标租户</span>
            <select value={tenantId} onChange={(event) => setTenantId(event.target.value)}>
              {!tenants.length && <option value="">当前页没有租户</option>}
              {tenants.map((tenant) => (
                <option key={tenant.tenantId} value={tenant.tenantId}>
                  {tenant.displayName}
                </option>
              ))}
            </select>
          </label>
          <div className="override-list">
            {overrides.map((item) => (
              <article key={item.tenantEntitlementId}>
                <strong>{item.entitlementCode}</strong>
                <small>
                  {item.scopeType} · {item.limitType}
                </small>
                <b>
                  {number(item.softLimit)} / {number(item.hardLimit)}
                </b>
                <p>{item.changeReason || '无变更说明'}</p>
              </article>
            ))}
            {!overrides.length && <div className="empty">当前租户没有权益覆盖</div>}
          </div>
        </section>
      </div>
      {modal === 'plan' && (
        <Modal title="创建不可变套餐版本" onClose={() => setModal(null)}>
          <form className="modal-form" onSubmit={submitPlan}>
            <div className="form-grid">
              <TextField
                label="套餐编码"
                value={planForm.planCode}
                onChange={(value) => setPlanForm({ ...planForm, planCode: value })}
              />
              <TextField
                label="套餐名称"
                value={planForm.planName}
                onChange={(value) => setPlanForm({ ...planForm, planName: value })}
              />
              <TextField
                label="版本"
                value={planForm.planVersion}
                onChange={(value) => setPlanForm({ ...planForm, planVersion: value })}
              />
              <NumberField
                label="月决策量"
                value={planForm.includedDecisions}
                onChange={(value) => setPlanForm({ ...planForm, includedDecisions: value })}
              />
              <NumberField
                label="月事件量"
                value={planForm.includedEvents}
                onChange={(value) => setPlanForm({ ...planForm, includedEvents: value })}
              />
              <NumberField
                label="峰值 QPS"
                value={planForm.maxQps}
                onChange={(value) => setPlanForm({ ...planForm, maxQps: value })}
              />
            </div>
            <label>
              <span>版本原因</span>
              <textarea
                required
                value={planForm.versionReason}
                onChange={(event) => setPlanForm({ ...planForm, versionReason: event.target.value })}
              />
            </label>
            <ModalActions busy={busy} onClose={() => setModal(null)} label="创建版本" />
          </form>
        </Modal>
      )}
      {modal === 'override' && (
        <Modal title="创建租户权益覆盖" onClose={() => setModal(null)}>
          <form className="modal-form" onSubmit={submitOverride}>
            <label>
              <span>权益项</span>
              <select
                value={overrideForm.entitlementCode}
                onChange={(event) => setOverrideForm({ ...overrideForm, entitlementCode: event.target.value })}
              >
                <option value="quota.decision.sync.monthly">同步决策月配额</option>
                <option value="quota.event.ingested.monthly">事件接收月配额</option>
              </select>
            </label>
            <div className="form-grid">
              <NumberField
                label="软阈值"
                value={overrideForm.softLimit}
                onChange={(value) => setOverrideForm({ ...overrideForm, softLimit: value })}
              />
              <NumberField
                label="硬额度"
                value={overrideForm.hardLimit}
                onChange={(value) => setOverrideForm({ ...overrideForm, hardLimit: value })}
              />
            </div>
            <label>
              <span>变更原因</span>
              <textarea
                required
                value={overrideForm.changeReason}
                onChange={(event) => setOverrideForm({ ...overrideForm, changeReason: event.target.value })}
              />
            </label>
            <ModalActions busy={busy} onClose={() => setModal(null)} label="应用覆盖" />
          </form>
        </Modal>
      )}
    </>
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

function TextField({ label, value, onChange }: { label: string; value: string; onChange: (value: string) => void }) {
  return (
    <label>
      <span>{label}</span>
      <input required value={value} onChange={(event) => onChange(event.target.value)} />
    </label>
  );
}

function NumberField({
  label,
  value,
  onChange,
}: {
  label: string;
  value?: number;
  onChange: (value?: number) => void;
}) {
  return (
    <label>
      <span>{label}</span>
      <input
        type="number"
        min="0"
        value={value ?? ''}
        onChange={(event) => onChange(event.target.value === '' ? undefined : Number(event.target.value))}
      />
    </label>
  );
}

function ModalActions({ busy, onClose, label }: { busy: boolean; onClose: () => void; label: string }) {
  return (
    <div className="modal-actions">
      <button type="button" className="ghost" onClick={onClose}>
        取消
      </button>
      <button className="primary" disabled={busy}>
        {busy ? '提交中...' : label}
      </button>
    </div>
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

function number(value?: number) {
  return value == null ? '∞' : value.toLocaleString();
}
