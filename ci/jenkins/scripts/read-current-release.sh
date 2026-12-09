#!/usr/bin/env bash
set -euo pipefail

RELEASE_DIR="$1"

test -s "${RELEASE_DIR}/current.txt"
test -s "${RELEASE_DIR}/history.txt"
grep -Fxq "$(cat "${RELEASE_DIR}/current.txt")" "${RELEASE_DIR}/history.txt"
cat "${RELEASE_DIR}/current.txt"
