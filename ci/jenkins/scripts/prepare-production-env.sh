#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/../../.." && pwd)"
SOURCE_ENV="$1"

install -m 600 "${SOURCE_ENV}" "${ROOT_DIR}/.env"
cd "${ROOT_DIR}"
docker compose -f compose.prod.yaml config --quiet
