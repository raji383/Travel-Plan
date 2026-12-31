#!/usr/bin/env bash
set -euo pipefail

ALLOW_MISSING=false
if [[ "$#" -eq 2 && "$1" == "--allow-missing" ]]; then
  ALLOW_MISSING=true
  shift
elif [[ "$#" -ne 1 ]]; then
  echo "Usage: $0 [--allow-missing] RELEASE_DIR" >&2
  exit 2
fi

RELEASE_DIR="$1"
CURRENT_FILE="${RELEASE_DIR}/current.txt"
HISTORY_FILE="${RELEASE_DIR}/history.txt"

if [[ ! -d "${RELEASE_DIR}" ]]; then
  if [[ ! -e "${RELEASE_DIR}" && ! -L "${RELEASE_DIR}" && "${ALLOW_MISSING}" == true ]]; then
    exit 0
  fi
  echo "Release state directory is missing: ${RELEASE_DIR}" >&2
  echo "Refusing deployment without a verified current production release." >&2
  echo "Restore the Jenkins release state or initialize it from the verified production tag." >&2
  exit 1
fi

if [[ ! -s "${CURRENT_FILE}" ]]; then
  if [[ "${ALLOW_MISSING}" == true ]]; then
    exit 0
  fi
  echo "Current release file is missing or empty: ${CURRENT_FILE}" >&2
  echo "Refusing deployment without a verified current production release." >&2
  exit 1
fi

if [[ ! -s "${HISTORY_FILE}" ]]; then
  if [[ "${ALLOW_MISSING}" == true ]]; then
    exit 0
  fi
  echo "Release history file is missing or empty: ${HISTORY_FILE}" >&2
  echo "Refusing deployment without a verified current production release." >&2
  exit 1
fi

CURRENT_TAG="$(cat "${CURRENT_FILE}")"
if [[ ! "${CURRENT_TAG}" =~ ^[0-9a-f]{12}$ ]]; then
  echo "Invalid current release tag in ${CURRENT_FILE}: ${CURRENT_TAG}" >&2
  exit 1
fi

if ! grep -Fxq "${CURRENT_TAG}" "${HISTORY_FILE}"; then
  echo "Current release tag ${CURRENT_TAG} is absent from ${HISTORY_FILE}" >&2
  exit 1
fi

printf '%s\n' "${CURRENT_TAG}"
