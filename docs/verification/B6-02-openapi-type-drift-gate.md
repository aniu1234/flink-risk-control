# B6-02 OpenAPI 类型漂移门禁

- 任务 ID：`B6-02`
- 状态：`DONE`
- 契约源：`contracts/openapi/riskflow-control.yaml`、`contracts/openapi/riskflow-operations.yaml`
- 生成产物：`frontend/src/api/generated/control.ts`、`frontend/src/api/generated/risk-operations.ts`

## 门禁逻辑

1. `npm run generate:api` 使用锁定版本的 `openapi-typescript` 重新生成 Control 与 Risk Operations 类型。
2. `git diff --exit-code -- src/api/generated/control.ts src/api/generated/risk-operations.ts` 检查生成产物是否提交。
3. CI 在生成校验后继续执行 ESLint 和生产构建。
4. 契约变化但生成类型未同步时，Pull Request 必须失败。

## 验收标准

- 干净生成场景返回 0。
- 人为制造生成文件漂移时返回非 0。
- 恢复生成文件后，Lint 与生产构建通过。

## 验收结果

- `npm run check` 返回 0，生成类型与 Control OpenAPI 3.1 契约一致。
- 临时漂移探针使 `git diff --exit-code` 返回非 0，门禁能够阻止未同步产物。
- 重新生成后差异归零，ESLint 与 Vite 生产构建通过。
- GitHub Actions 前端任务按“安装依赖、校验生成类型、Lint、构建”顺序执行。
