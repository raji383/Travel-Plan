#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/../../.." && pwd)"
SERVICE="$1"

cd "${ROOT_DIR}/backend/${SERVICE}"
chmod +x mvnw

# Limit memory so the test JVM forks do not get killed by the OOM killer
# on RAM-constrained CI VMs. Run one test fork at a time and cap each
# fork's heap.
export MAVEN_OPTS="${MAVEN_OPTS:--Xmx512m}"

./mvnw --batch-mode --no-transfer-progress verify \
    -DforkCount=1 \
    -DargLine="-Xmx448m"
