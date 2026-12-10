#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/../../.." && pwd)"
IMAGE_NAME="$1"
CONTEXT="$2"
IMAGE_TAG="$3"

cd "${ROOT_DIR}"
docker build -f "${CONTEXT}/Dockerfile" -t "${IMAGE_NAME}:${IMAGE_TAG}" "${CONTEXT}"
