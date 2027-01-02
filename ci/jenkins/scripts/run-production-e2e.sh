#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/../../.." && pwd)"
ENV_FILE="${ROOT_DIR}/.env"

if [[ ! -r "${ENV_FILE}" ]]; then
    echo "Production .env is missing or unreadable: ${ENV_FILE}" >&2
    exit 1
fi

set -a
source "${ENV_FILE}"
set +a

FRONTEND_PORT="${FRONTEND_HTTPS_PORT:-8443}"
EUREKA_URL="http://127.0.0.1:${REGISTRY_HOST_PORT:-8761}/eureka"
API_URL="https://127.0.0.1:${FRONTEND_PORT}/"
FRONTEND_URL="https://127.0.0.1:${FRONTEND_PORT}/"

wait_for_url() {
    local name="$1"
    local url="$2"
    local deadline=$((SECONDS + 300))

    while (( SECONDS < deadline)); do
        if curl -kfsS "${url}" >/dev/null 2>&1; then
            echo "${name} is ready: ${url}"
            return 0
        fi
        echo "Waiting for ${name}..."
        sleep 5
    done

    echo "Timed out waiting for ${name}: ${url}" >&2
    return 1
}

wait_for_eureka_app() {
    local app_name="$1"
    local deadline=$((SECONDS + 300))

    while (( SECONDS < deadline)); do
        local xml
        if xml="$(curl -fsS -H 'Accept: application/xml' "${EUREKA_URL}/apps/${app_name}" 2>/dev/null)"; then
            if grep -q '<status>UP</status>' <<< "${xml}"; then
                echo "Eureka application ${app_name} is UP"
                return 0
            fi
        fi
        echo "Waiting for Eureka application ${app_name}..."
        sleep 5
    done

    echo "Timed out waiting for Eureka application ${app_name}" >&2
    return 1
}

wait_for_gateway() {
    local deadline=$((SECONDS + 300))

    while (( SECONDS < deadline)); do
        local status
        status="$(curl -k -sS -o /dev/null -w '%{http_code}' \
            -H 'Content-Type: application/json' \
            -d '{"username":"e2e-readiness@example.test","password":"BadPass123!"}' \
            "${API_URL}api/auth/login" 2>/dev/null || true)"

        if [[ "${status}" != '000' && "${status}" != '502' && "${status}" != '503' && "${status}" != '504' && -n "${status}" ]]; then
            echo "Production API gateway is ready: ${API_URL}api/"
            return 0
        fi
        echo 'Waiting for production API gateway...'
        sleep 5
    done

    echo 'Timed out waiting for production API gateway.' >&2
    return 1
}

wait_for_url 'Eureka' "${EUREKA_URL}/apps"
wait_for_eureka_app 'USERS'
wait_for_eureka_app 'TRAVEL'
wait_for_eureka_app 'PAYMENT'
wait_for_eureka_app 'SEARCH-SERVICE'
wait_for_gateway
wait_for_url 'Production frontend' "${FRONTEND_URL}login"

cd "${ROOT_DIR}/frontend"
export E2E_API_URL="${API_URL}"
export E2E_FRONTEND_URL="${FRONTEND_URL}"
export E2E_ADMIN_EMAIL="${ADMIN_EMAIL:?Set ADMIN_EMAIL in production environment}"
export E2E_ADMIN_PASSWORD="${ADMIN_PASSWORD:?Set ADMIN_PASSWORD in production environment}"
export NODE_TLS_REJECT_UNAUTHORIZED=0

npm run test:e2e:stack
