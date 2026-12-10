#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/../../.." && pwd)"

mkdir -p "${ROOT_DIR}/frontend/certs"
install -m 644 "${FRONTEND_CERT}" "${ROOT_DIR}/frontend/certs/localhost.crt"
install -m 640 "${FRONTEND_KEY}" "${ROOT_DIR}/frontend/certs/localhost.key"
install -m 640 "${GATEWAY_KEYSTORE}" "${ROOT_DIR}/backend/api-gateway/src/main/resources/gateway-keystore.p12"

test -s "${ROOT_DIR}/frontend/certs/localhost.crt"
test -s "${ROOT_DIR}/frontend/certs/localhost.key"
test -s "${ROOT_DIR}/backend/api-gateway/src/main/resources/gateway-keystore.p12"
