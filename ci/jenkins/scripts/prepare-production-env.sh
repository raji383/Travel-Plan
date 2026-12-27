#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/../../.." && pwd)"
SOURCE_ENV="$1"
TARGET_ENV="${ROOT_DIR}/.env"

if [[ ! -r "${SOURCE_ENV}" ]]; then
    echo "Production environment source file is not readable." >&2
    exit 1
fi

python3 - "${SOURCE_ENV}" "${TARGET_ENV}" <<'PY'
import hashlib
import hmac
import os
import sys

source, target = sys.argv[1], sys.argv[2]

with open(source, encoding="utf-8") as env_file:
    lines = env_file.read().splitlines()

values = {}
for line in lines:
    stripped = line.strip()
    if not stripped or stripped.startswith("#") or "=" not in stripped:
        continue
    key, value = stripped.split("=", 1)
    value = value.strip()
    if len(value) >= 2 and value[0] == value[-1] and value[0] in "\"'":
        value = value[1:-1]
    values[key.strip()] = value


def derived_secret(label: str) -> str:
    base_secret = values.get("JWT_SECRET", "").strip()
    if not base_secret:
        raise SystemExit("JWT_SECRET must be configured in the production environment file")
    return hmac.new(
        base_secret.encode("utf-8"),
        label.encode("utf-8"),
        hashlib.sha256,
    ).hexdigest()


additions = []
if not values.get("KAFKA_SASL_USERNAME", "").strip():
    additions.append(("KAFKA_SASL_USERNAME", "travel-plan-kafka"))
if not values.get("KAFKA_SASL_PASSWORD", "").strip():
    additions.append(("KAFKA_SASL_PASSWORD", derived_secret("travel-plan:kafka-sasl-password")))
if not values.get("INTERNAL_GATEWAY_SECRET", "").strip():
    additions.append(("INTERNAL_GATEWAY_SECRET", derived_secret("travel-plan:internal-gateway-secret")))
if not values.get("REDIS_PASSWORD", "").strip():
    additions.append(("REDIS_PASSWORD", derived_secret("travel-plan:redis-password")))

fd = os.open(target, os.O_WRONLY | os.O_CREAT | os.O_TRUNC, 0o600)
with os.fdopen(fd, "w", encoding="utf-8") as target_file:
    for line in lines:
        target_file.write(line + "\n")
    if additions:
        target_file.write("\n")
        for key, value in additions:
            target_file.write(f"{key}={value}\n")
PY

chmod 600 "${TARGET_ENV}"
cd "${ROOT_DIR}"
docker compose -f compose.prod.yaml config --quiet
