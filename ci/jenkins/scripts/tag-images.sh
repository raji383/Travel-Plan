#!/usr/bin/env bash
set -euo pipefail

SOURCE_TAG="$1"
TARGET_TAG="$2"
shift 2

for service in "$@"; do
  docker tag "travel-plan-${service}:${SOURCE_TAG}" "travel-plan-${service}:${TARGET_TAG}"
done
