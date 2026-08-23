// 官网公共门户导航配置。一级页面按 PRD 7.1「产品官网与公共门户」定义。
// 顶部主导航只保留最常访问的 5 项，首页通过品牌标识回归；客户服务/法务在页脚可达。

export interface PublicNavItem {
  label: string;
  to: string;
}

// 顶部主导航
export const publicNav: PublicNavItem[] = [
  { label: '产品', to: '/product' },
  { label: '解决方案', to: '/solutions' },
  { label: '架构与安全', to: '/architecture' },
  { label: '价格', to: '/pricing' },
  { label: '开发者资源', to: '/docs' },
];

// 页脚分组导航（含客户服务、法务二级入口）
export const publicFooterNav: { title: string; links: [string, string][] }[] = [
  {
    title: '产品',
    links: [
      ['核心能力', '/product'],
      ['产品架构', '/architecture'],
      ['价格方案', '/pricing'],
    ],
  },
  {
    title: '场景',
    links: [
      ['账号安全', '/solutions'],
      ['交易风控', '/solutions'],
      ['营销反作弊', '/solutions'],
      ['API 防滥用', '/solutions'],
    ],
  },
  {
    title: '资源',
    links: [
      ['开发者中心', '/docs'],
      ['快速开始', '/docs'],
      ['服务状态', '/support'],
      ['帮助中心', '/support'],
    ],
  },
  {
    title: '公司',
    links: [
      ['联系我们', '/support'],
      ['申请试用', '/trial'],
      ['隐私政策', '/legal'],
      ['服务条款', '/legal'],
    ],
  },
];

// 首页门户导流卡（信息架构总览）
export const portalCards: { kicker: string; title: string; copy: string; to: string }[] = [
  {
    kicker: 'PRODUCT',
    title: '产品能力',
    copy: '在线决策、流式检测、策略中心与风险运营，构成一套持续运转的决策系统。',
    to: '/product',
  },
  {
    kicker: 'SOLUTIONS',
    title: '解决方案',
    copy: '账号安全、交易风控、营销反作弊与 API 防滥用，统一事件模型覆盖多风险域。',
    to: '/solutions',
  },
  {
    kicker: 'ARCHITECTURE',
    title: '架构与安全',
    copy: '控制面与数据面解耦，多租户隔离作为系统边界，配置可灰度可回滚。',
    to: '/architecture',
  },
  {
    kicker: 'PRICING',
    title: '价格方案',
    copy: '开发者、专业与企业版按事件量与 SLA 分层，所有版本含核心在线决策。',
    to: '/pricing',
  },
  {
    kicker: 'DEVELOPERS',
    title: '开发者资源',
    copy: '快速开始、API、SDK、事件协议与服务状态，降低接入门槛。',
    to: '/docs',
  },
  {
    kicker: 'SUPPORT',
    title: '客户服务',
    copy: '帮助中心、服务状态与联系入口，保障持续服务与响应。',
    to: '/support',
  },
];
