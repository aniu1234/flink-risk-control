#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT_DIR"

command -v mvn >/dev/null 2>&1 || { echo "mvn is required" >&2; exit 1; }
command -v npm >/dev/null 2>&1 || { echo "npm is required" >&2; exit 1; }
command -v go >/dev/null 2>&1 || { echo "go is required" >&2; exit 1; }

echo "Formatting Java modules..."
mvn spotless:apply
mvn -f sdks/java/riskflow-sdk/pom.xml spotless:apply

echo "Formatting Go SDK..."
find sdks/go -type f -name '*.go' -print0 | xargs -0 gofmt -w

echo "Formatting frontend, contracts, Node.js SDK and documents..."
npm --prefix frontend run format:repo
