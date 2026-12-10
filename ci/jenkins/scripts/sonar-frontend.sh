#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/../../.." && pwd)"
LCOV_PATH="$1"
PROJECT_KEY="$2"

cd "${ROOT_DIR}/frontend"

test -f "${LCOV_PATH}"
npx --yes @sonar/scan@4.3.8 \
  -Dsonar.host.url="${SONAR_HOST_URL}" \
  "-Dsonar.projectKey=${PROJECT_KEY}" \
  "-Dsonar.projectName=${PROJECT_KEY}" \
  -Dsonar.sources=src \
  -Dsonar.tests=src \
  "-Dsonar.test.inclusions=**/*.spec.ts,**/*.test.ts" \
  "-Dsonar.coverage.exclusions=**/*.spec.ts,**/*.test.ts" \
  -Dsonar.token="${SONAR_AUTH_TOKEN}" \
  "-Dsonar.javascript.lcov.reportPaths=${LCOV_PATH}"
