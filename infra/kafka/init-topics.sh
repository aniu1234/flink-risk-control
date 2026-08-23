#!/usr/bin/env bash
set -euo pipefail

bootstrap_servers="${KAFKA_BOOTSTRAP_SERVERS:-kafka:29092}"
partitions="${KAFKA_TOPIC_PARTITIONS:-3}"
replication_factor="${KAFKA_TOPIC_REPLICATION_FACTOR:-1}"

topics=(
  risk.event.ingest.v1
  risk.event.late.v1
  risk.decision.fact.v1
  risk.decision.fact.dlq.v1
  risk.analytics.projection.dlq.v1
  riskflow.config.commands
  login-events
  order-events
  activity-events
  risk-results
)

for topic in "${topics[@]}"; do
  kafka-topics \
    --bootstrap-server "${bootstrap_servers}" \
    --create \
    --if-not-exists \
    --topic "${topic}" \
    --partitions "${partitions}" \
    --replication-factor "${replication_factor}"
done

echo "RiskFlow Kafka topics are ready."
