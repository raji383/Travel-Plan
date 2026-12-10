#!/usr/bin/env bash
set -euo pipefail

IMAGE_TAG="$1"
shift

for service in "$@"; do
  docker image inspect "travel-plan-${service}:${IMAGE_TAG}" >/dev/null
done
