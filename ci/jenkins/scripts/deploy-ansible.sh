#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/../../.." && pwd)"

cd "${ROOT_DIR}/ci/ansible"
ansible-playbook -i inventory/hosts.ini playbooks/deploy.yml -e deployment_build_images=false
