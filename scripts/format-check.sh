#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT_DIR"

command -v mvn >/dev/null 2>&1 || { echo "mvn is required" >&2; exit 1; }
command -v npm >/dev/null 2>&1 || { echo "npm is required" >&2; exit 1; }
command -v go >/dev/null 2>&1 || { echo "go is required" >&2; exit 1; }
command -v rg >/dev/null 2>&1 || { echo "rg is required" >&2; exit 1; }

echo "Checking Java data model annotations..."
if DATA_ANNOTATION_MATCHES="$(rg -n --glob '*.java' 'lombok\.Data|@Data\b' .)"; then
    echo "lombok @Data is not allowed; use records or targeted Lombok annotations:" >&2
    echo "$DATA_ANNOTATION_MATCHES" >&2
    exit 1
fi

echo "Checking Java formatting..."
mvn spotless:check
mvn -f sdks/java/riskflow-sdk/pom.xml spotless:check

echo "Checking Go SDK formatting..."
UNFORMATTED_GO="$(gofmt -l sdks/go)"
if [[ -n "$UNFORMATTED_GO" ]]; then
    echo "The following Go files require formatting:" >&2
    echo "$UNFORMATTED_GO" >&2
    exit 1
fi

echo "Checking frontend, contracts, Node.js SDK and documents..."
npm --prefix frontend run format:repo:check
