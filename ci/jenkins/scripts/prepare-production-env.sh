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


# Always derive security-sensitive values from JWT_SECRET so the deployed
# .env is consistent regardless of what the source credential file contains.
# This prevents stale or wrong values (e.g. travl-kafka / password-kafka)
# from breaking Kafka SASL authentication.
derived = {
    "KAFKA_SASL_USERNAME": "travel-plan-kafka",
    "KAFKA_SASL_PASSWORD": derived_secret("travel-plan:kafka-sasl-password"),
    "INTERNAL_GATEWAY_SECRET": derived_secret("travel-plan:internal-gateway-secret"),
    "REDIS_PASSWORD": derived_secret("travel-plan:redis-password"),
}

# Remove any existing lines for keys we are deriving, so there are no
# duplicates or stale wrong values in the output.
kept = []
seen_keys = set()
for line in lines:
    stripped = line.strip()
    if stripped and not stripped.startswith("#") and "=" in stripped:
        key = stripped.split("=", 1)[0].strip()
        if key in derived:
            seen_keys.add(key)
            continue
    kept.append(line)

fd = os.open(target, os.O_WRONLY | os.O_CREAT | os.O_TRUNC, 0o600)
with os.fdopen(fd, "w", encoding="utf-8") as target_file:
    for line in kept:
        target_file.write(line + "\n")
    target_file.write("\n")
    for key, value in derived.items():
        target_file.write(f"{key}={value}\n")

PY

chmod 600 "${TARGET_ENV}"
cd "${ROOT_DIR}"
docker compose -f compose.prod.yaml config --quiet