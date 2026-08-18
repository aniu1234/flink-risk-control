#!/usr/bin/env bash
set -euo pipefail

repo_root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
compose_file="${repo_root}/infra/docker/compose.yaml"
env_file="${repo_root}/infra/docker/.env.example"
project_name="${COMPOSE_PROJECT_NAME:-riskflow-b006}"

set -a
# shellcheck disable=SC1090
source "${env_file}"
set +a

# Keep the acceptance environment isolated from a developer's regular local stack.
export MYSQL_HOST_PORT="${SMOKE_MYSQL_HOST_PORT:-13306}"
export REDIS_HOST_PORT="${SMOKE_REDIS_HOST_PORT:-16379}"
export KAFKA_HOST_PORT="${SMOKE_KAFKA_HOST_PORT:-19092}"
export CLICKHOUSE_HTTP_HOST_PORT="${SMOKE_CLICKHOUSE_HTTP_HOST_PORT:-18123}"
export CLICKHOUSE_NATIVE_HOST_PORT="${SMOKE_CLICKHOUSE_NATIVE_HOST_PORT:-19000}"

compose() {
  docker compose --project-name "${project_name}" --env-file "${env_file}" -f "${compose_file}" "$@"
}

cleanup() {
  if [[ "${KEEP_RUNNING:-0}" != "1" ]]; then
    compose down --volumes --remove-orphans >/dev/null 2>&1 || true
  fi
}
trap cleanup EXIT

wait_for_health() {
  local service="$1"
  local container_id status
  for _ in $(seq 1 60); do
    container_id="$(compose ps -q "${service}")"
    if [[ -n "${container_id}" ]]; then
      status="$(docker inspect --format='{{if .State.Health}}{{.State.Health.Status}}{{else}}{{.State.Status}}{{end}}' "${container_id}")"
      if [[ "${status}" == "healthy" || "${status}" == "running" ]]; then
        echo "${service}=healthy"
        return 0
      fi
      if [[ "${status}" == "exited" || "${status}" == "dead" ]]; then
        compose logs "${service}"
        return 1
      fi
    fi
    sleep 2
  done
  compose logs "${service}"
  echo "Timed out waiting for ${service}" >&2
  return 1
}

compose up -d mysql redis kafka clickhouse kafka-init

for service in mysql redis kafka clickhouse; do
  wait_for_health "${service}"
done

kafka_init_id="$(compose ps -aq kafka-init)"
kafka_init_complete=0
for _ in $(seq 1 30); do
  kafka_init_status="$(docker inspect --format='{{.State.Status}}' "${kafka_init_id}")"
  if [[ "${kafka_init_status}" == "exited" ]]; then
    kafka_init_exit="$(docker inspect --format='{{.State.ExitCode}}' "${kafka_init_id}")"
    [[ "${kafka_init_exit}" == "0" ]] || { compose logs kafka-init; exit 1; }
    kafka_init_complete=1
    break
  fi
  sleep 1
done
[[ "${kafka_init_complete}" == "1" ]] || { compose logs kafka-init; echo "Timed out waiting for kafka-init" >&2; exit 1; }

table_count="$(compose exec -T mysql mysql -u"${MYSQL_USER}" -p"${MYSQL_PASSWORD}" -N riskflow_saas -e \
  "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='riskflow_saas';" 2>/dev/null)"
[[ "${table_count}" -ge 90 ]] || { echo "mysql_table_count=${table_count}, expected >= 90" >&2; exit 1; }
echo "mysql_schema_tables=${table_count}"

redis_ping="$(compose exec -T redis redis-cli -a "${REDIS_PASSWORD}" --no-auth-warning ping)"
[[ "${redis_ping}" == "PONG" ]] || { echo "redis_ping=${redis_ping}" >&2; exit 1; }
echo "redis_ping=PONG"

kafka_topics="$(compose exec -T kafka kafka-topics --bootstrap-server kafka:29092 --list)"
for topic in risk.event.ingest.v1 risk.decision.fact.v1 risk.decision.fact.dlq.v1 \
  risk.analytics.projection.dlq.v1 riskflow.config.commands; do
  grep -Fxq "${topic}" <<<"${kafka_topics}" || { echo "missing_kafka_topic=${topic}" >&2; exit 1; }
done
echo "kafka_contract_topics=ready"

clickhouse_table_count="$(compose exec -T clickhouse clickhouse-client \
  --user "${CLICKHOUSE_USER}" --password "${CLICKHOUSE_PASSWORD}" \
  --query "SELECT count() FROM system.tables WHERE database='riskflow' AND name='decision_fact_projection'")"
[[ "${clickhouse_table_count}" == "1" ]] || { echo "clickhouse_projection_table=${clickhouse_table_count}" >&2; exit 1; }
echo "clickhouse_projection_table=ready"

echo "RiskFlow infrastructure smoke passed."
if [[ "${KEEP_RUNNING:-0}" == "1" ]]; then
  echo "Compose project ${project_name} remains running."
fi
