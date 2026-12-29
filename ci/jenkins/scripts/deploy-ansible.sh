#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/../../.." && pwd)"

resolve_ansible_playbook() {
    if command -v ansible-playbook >/dev/null 2>&1; then
        command -v ansible-playbook
        return 0
    fi

    local candidate
    for candidate in \
        /opt/ansible/bin/ansible-playbook \
        "${HOME}/.local/bin/ansible-playbook"; do
        if [[ -x "${candidate}" ]]; then
            printf '%s\n' "${candidate}"
            return 0
        fi
    done

    return 1
}

if ! ANSIBLE_PLAYBOOK="$(resolve_ansible_playbook)"; then
    echo "ansible-playbook not found; installing Ansible for deployment." >&2
    "${ROOT_DIR}/scripts/install-ansible.sh"
    ANSIBLE_PLAYBOOK="$(resolve_ansible_playbook)"
fi

if [[ -d /opt/ansible/collections && -z "${ANSIBLE_COLLECTIONS_PATH:-}" ]]; then
    export ANSIBLE_COLLECTIONS_PATH="/opt/ansible/collections"
fi

cd "${ROOT_DIR}/ci/ansible"
REPLICA_COUNT="${REPLICA_COUNT:-1}"
exec "${ANSIBLE_PLAYBOOK}" -i inventory/hosts.ini playbooks/deploy.yml -e deployment_build_images=false -e "replica_count=${REPLICA_COUNT}"
