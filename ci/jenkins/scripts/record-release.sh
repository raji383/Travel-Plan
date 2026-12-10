#!/usr/bin/env bash
set -euo pipefail

MODE="$1"
RELEASE_DIR="$2"
TAG="$3"

umask 077
mkdir -p "${RELEASE_DIR}"
touch "${RELEASE_DIR}/history.txt"

if [[ "${MODE}" == "deploy" ]]; then
  if ! grep -Fxq "${TAG}" "${RELEASE_DIR}/history.txt"; then
    printf '%s\n' "${TAG}" >> "${RELEASE_DIR}/history.txt"
  fi
elif [[ "${MODE}" != "rollback" ]]; then
  echo "Unknown release mode: ${MODE}" >&2
  exit 2
fi

printf '%s\n' "${TAG}" > "${RELEASE_DIR}/current.txt.tmp"
mv -f "${RELEASE_DIR}/current.txt.tmp" "${RELEASE_DIR}/current.txt"
chmod 700 "${RELEASE_DIR}"
chmod 600 "${RELEASE_DIR}/history.txt" "${RELEASE_DIR}/current.txt"
