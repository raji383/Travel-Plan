#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/../../.." && pwd)"
SERVICE="$1"
SONAR_MAVEN="$2"
SONAR_PROJECT_PREFIX="$3"

cd "${ROOT_DIR}/backend/${SERVICE}"

echo "Analyzing backend service: ${SERVICE}"
test -f target/site/jacoco/jacoco.xml
ls target/surefire-reports

./mvnw --batch-mode --no-transfer-progress \
  "${SONAR_MAVEN}:sonar" \
  "-Dsonar.projectKey=${SONAR_PROJECT_PREFIX}-${SERVICE,,}" \
  "-Dsonar.projectName=${SONAR_PROJECT_PREFIX}-${SERVICE,,}" \
  -Dsonar.host.url="${SONAR_HOST_URL}" \
  -Dsonar.token="${SONAR_AUTH_TOKEN}" \
  -Dsonar.coverage.jacoco.xmlReportPaths=target/site/jacoco/jacoco.xml
