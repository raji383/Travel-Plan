#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/../../.." && pwd)"
SERVICE="$1"

cd "${ROOT_DIR}/backend/${SERVICE}"
chmod +x mvnw
./mvnw --batch-mode --no-transfer-progress clean package -DskipTests
