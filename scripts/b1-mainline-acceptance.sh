#!/usr/bin/env bash
set -euo pipefail

BASE_URL="${RISKFLOW_BASE_URL:-http://127.0.0.1:18081/api/v1}"
IDENTITY_ASSERTION="${RISKFLOW_IDENTITY_ASSERTION:-b1-06-identity-secret-32-bytes-minimum}"
TMP_DIR="$(mktemp -d)"
trap 'rm -rf "$TMP_DIR"' EXIT

TENANT_A='tnt_0000000000000000000001'
WORKSPACE_A='wks_0000000000000000000001'
APP_A='app_0000000000000000000001'
ENV_A='env_0000000000000000000001'
MEMBER_A='mem_0000000000000000000001'
TENANT_B='tnt_0000000000000000000002'
WORKSPACE_B='wks_0000000000000000000002'
APP_B='app_0000000000000000000002'

request() {
  local name="$1" method="$2" url="$3" expected="$4" data="${5:-}" token="${6:-}"
  local args=(-sS -o "$TMP_DIR/$name.json" -w '%{http_code}' -X "$method" "$url")
  if [[ -n "$data" ]]; then args+=(-H 'Content-Type: application/json' --data "$data"); fi
  if [[ -n "$token" ]]; then args+=(-H "Authorization: Bearer $token"); fi
  args+=(-H "X-Request-Id: b106-$name-$(date +%s%N)" -H "X-Trace-Id: b106-$name")
  if [[ "$name" == 'login' ]]; then args+=(-H "X-RiskFlow-Identity-Assertion: $IDENTITY_ASSERTION"); fi
  local status
  status="$(curl "${args[@]}")"
  if [[ "$status" != "$expected" ]]; then
    echo "[FAIL] $name expected HTTP $expected, got $status" >&2
    cat "$TMP_DIR/$name.json" >&2 || true
    exit 1
  fi
  echo "[PASS] $name HTTP $status"
}

json_value() {
  ruby -rjson -e 'value=JSON.parse(File.read(ARGV[0])); ARGV[1].split(".").each { |key| value=value.fetch(key) }; puts value' "$1" "$2"
}

LOGIN_PAYLOAD="{\"memberId\":\"$MEMBER_A\",\"workspaceId\":\"$WORKSPACE_A\",\"appId\":\"$APP_A\",\"environment\":\"$ENV_A\",\"sessionPurpose\":\"WEB\",\"expiresInSeconds\":900,\"identityProvider\":\"oidc\",\"providerSubject\":\"b1-mainline-user\"}"
request login POST "$BASE_URL/auth/sessions" 201 "$LOGIN_PAYLOAD"
ACCESS_TOKEN="$(json_value "$TMP_DIR/login.json" accessToken)"
REFRESH_TOKEN="$(json_value "$TMP_DIR/login.json" refreshToken)"

request scopes GET "$BASE_URL/me/scopes" 200 '' "$ACCESS_TOKEN"
ruby -rjson -e 'd=JSON.parse(File.read(ARGV[0])); abort "unexpected tenant scope" unless d.fetch("tenants").map { |x| x.fetch("tenantId") } == [ARGV[1]]' "$TMP_DIR/scopes.json" "$TENANT_A"
echo '[PASS] available scopes exclude tenant B'

request access GET "$BASE_URL/me/access" 200 '' "$ACCESS_TOKEN"
ruby -rjson -e 'd=JSON.parse(File.read(ARGV[0])); abort "menu mismatch" unless d.fetch("menus").map { |x| x.fetch("key") } == ["strategy"]; abort "DENY missing" unless d.fetch("deniedPermissions").include?("release.read")' "$TMP_DIR/access.json"
echo '[PASS] DENY removes release menu'

request no_session GET "$BASE_URL/tenants/$TENANT_A/workspaces/$WORKSPACE_A/applications/$APP_A" 401
request cross_tenant GET "$BASE_URL/tenants/$TENANT_B/workspaces/$WORKSPACE_B/applications/$APP_B" 404 '' "$ACCESS_TOKEN"

request refresh POST "$BASE_URL/auth/sessions/refresh" 200 "{\"refreshToken\":\"$REFRESH_TOKEN\"}"
NEW_ACCESS_TOKEN="$(json_value "$TMP_DIR/refresh.json" accessToken)"
request refresh_replay POST "$BASE_URL/auth/sessions/refresh" 409 "{\"refreshToken\":\"$REFRESH_TOKEN\"}"
request logout DELETE "$BASE_URL/auth/sessions/current" 204 '' "$NEW_ACCESS_TOKEN"
request logged_out GET "$BASE_URL/tenants/$TENANT_A/workspaces/$WORKSPACE_A/applications/$APP_A" 401 '' "$NEW_ACCESS_TOKEN"

echo 'B1-06 mainline acceptance passed'
