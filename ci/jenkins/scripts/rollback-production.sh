#!/usr/bin/env bash
set -euo pipefail

SELECTED_TAG="$1"
CURRENT_TAG="$2"
shift 2

if [[ ! "${SELECTED_TAG}" =~ ^[0-9a-f]{12}$ ]]; then
  echo "Invalid selected release tag: ${SELECTED_TAG}" >&2
  exit 2
fi

if [[ ! "${CURRENT_TAG}" =~ ^[0-9a-f]{12}$ ]]; then
  echo "Invalid current release tag: ${CURRENT_TAG}" >&2
  exit 2
fi

if [[ "$#" -eq 0 ]]; then
  echo "No services supplied for rollback." >&2
  exit 2
fi

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"

"${SCRIPT_DIR}/inspect-images.sh" "${SELECTED_TAG}" "$@"
"${SCRIPT_DIR}/inspect-images.sh" "${CURRENT_TAG}" "$@"

echo "Rolling back application images to ${SELECTED_TAG}"
"${SCRIPT_DIR}/tag-images.sh" "${SELECTED_TAG}" prod "$@"

if ! "${SCRIPT_DIR}/deploy-ansible.sh"; then
  echo "Rollback deployment failed. Attempting recovery to ${CURRENT_TAG}" >&2

  "${SCRIPT_DIR}/tag-images.sh" "${CURRENT_TAG}" prod "$@"

  if "${SCRIPT_DIR}/deploy-ansible.sh"; then
    echo "Recovery to ${CURRENT_TAG} succeeded after rollback failure." >&2
  else
    echo "CRITICAL: Rollback and recovery both failed. Manual production intervention is required." >&2
    echo "Current release: ${CURRENT_TAG}. Selected release: ${SELECTED_TAG}" >&2
    exit 1
  fi

  exit 3
fi

echo "Application rollback deployed successfully: ${SELECTED_TAG}"
