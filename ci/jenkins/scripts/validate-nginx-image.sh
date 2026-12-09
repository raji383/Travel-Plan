#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/../../.." && pwd)"
IMAGE_TAG="$1"
CONTAINER_NAME="$2"

trap 'docker rm -f "${CONTAINER_NAME}" >/dev/null 2>&1 || true' EXIT

docker create \
  --name "${CONTAINER_NAME}" \
  --entrypoint /bin/sh \
  "travel-plan-frontend:${IMAGE_TAG}" \
  -c 'mkdir -p /etc/nginx/certs && cp /tmp/certs/* /etc/nginx/certs/ && nginx -t' \
  >/dev/null

docker cp "${ROOT_DIR}/frontend/certs" "${CONTAINER_NAME}:/tmp/"
docker start "${CONTAINER_NAME}" >/dev/null
test "$(docker wait "${CONTAINER_NAME}")" -eq 0
