export interface Scope { tenantId: string; workspaceId: string; appId: string; environmentId: string; }
export interface RuleSetView {
  ruleSetId: string; ruleSetCode: string; ruleSetName: string;
  scenario: 'LOGIN' | 'OFFER' | 'ORDER' | 'ACTIVITY' | 'CUSTOM';
  purpose: 'BLOCK' | 'VERIFY' | 'RISK_SCORE'; status: string;
  activeVersionNo: number; draftVersionNo: number; createdAt: string;
}
export interface ReleaseView {
  releaseId: string; releaseNo: string; releaseType: string; releaseStatus: string;
  sourceRuntimeSnapshotId?: string; targetRuntimeSnapshotId?: string;
  rolloutPlanJson: string; createdAt: string; updatedAt: string;
}
export interface RuleView {
  ruleId: string; ruleSetId: string; ruleCode: string; ruleName: string; ruleCategory: string;
  ruleType: string; actionRecommendation: string; priority: number; riskScoreWeight: number;
  status: string; currentVersionNo: number; activeVersionNo: number; createdAt: string;
}
export interface RuleVersionView {
  ruleVersionId: string; ruleId: string; versionNo: number; dslLanguage: string; dslText: string;
  compiledChecksum?: string; status: string; approvedBy?: string; approvedAt?: string; createdAt: string;
}
export interface RuntimeAckView {
  ackId: string; releaseId: string; runtimeType: string; instanceId: string; stage: string;
  status: string; runtimeVersion?: string; message?: string; receivedAt: string;
}
export interface RuleDiagnosticView {
  valid: boolean; matched: boolean | null; durationMicros: number;
  errorCode?: string; errorMessage?: string;
}
