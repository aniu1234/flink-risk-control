export function moduleGroup(order: number) {
  if (order === 0) return '控制台';
  if (order < 100) return '组织与安全';
  if (order < 200) return '风险工作台';
  if (order < 300) return '服务与增长';
  return '平台治理';
}
