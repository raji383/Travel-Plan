#!/usr/bin/env bash
set -euo pipefail

RELEASE_DIR="$1"

test -s "${RELEASE_DIR}/history.txt"
cat "${RELEASE_DIR}/history.txt"
