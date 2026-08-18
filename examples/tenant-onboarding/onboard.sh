#!/usr/bin/env bash
set -euo pipefail

RISKFLOW_CONTROL_URL="${RISKFLOW_CONTROL_URL:-http://127.0.0.1:8080}"
RISKFLOW_ONBOARDING_REQUEST_ID="${RISKFLOW_ONBOARDING_REQUEST_ID:-onboard-acme-demo-001}"
RISKFLOW_OPERATOR_ID="${RISKFLOW_OPERATOR_ID:-platform-admin-001}"
RISKFLOW_TRACE_ID="${RISKFLOW_TRACE_ID:-trace-${RISKFLOW_ONBOARDING_REQUEST_ID}}"
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"

curl_args=(
  -sS -i -X POST
  "${RISKFLOW_CONTROL_URL}/api/v1/tenant-onboardings"
  -H "Content-Type: application/json"
  -H "X-Request-Id: ${RISKFLOW_ONBOARDING_REQUEST_ID}"
  -H "X-Operator-Id: ${RISKFLOW_OPERATOR_ID}"
  -H "X-Trace-Id: ${RISKFLOW_TRACE_ID}"
  --data "@${SCRIPT_DIR}/request.json"
)

if [[ -n "${RISKFLOW_ACCESS_TOKEN:-}" ]]; then
  curl_args+=( -H "Authorization: Bearer ${RISKFLOW_ACCESS_TOKEN}" )
fi

curl "${curl_args[@]}"
