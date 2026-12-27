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

refresh_local_host_key() {
    local ssh_dir="${HOME}/.ssh"
    local known_hosts="${ssh_dir}/known_hosts"
    local host_keys

    mkdir -p "${ssh_dir}"
    chmod 0700 "${ssh_dir}"
    touch "${known_hosts}"
    chmod 0600 "${known_hosts}"

    if ! host_keys="$(ssh-keyscan -T 10 -p 22 127.0.0.1 2>/dev/null)" || [[ -z "${host_keys}" ]]; then
        echo "Failed to obtain the SSH host key for 127.0.0.1:22." >&2
        return 1
    fi

    # The inventory targets the local host over loopback. Refresh its entry so a
    # fresh Jenkins home or rotated host key does not break deployment.
    ssh-keygen -R '127.0.0.1' -f "${known_hosts}" >/dev/null 2>&1 || true
    ssh-keygen -R '[127.0.0.1]:22' -f "${known_hosts}" >/dev/null 2>&1 || true
    printf '%s\n' "${host_keys}" >> "${known_hosts}"
}

refresh_local_host_key

cd "${ROOT_DIR}/ci/ansible"
exec "${ANSIBLE_PLAYBOOK}" -i inventory/hosts.ini playbooks/deploy.yml -e deployment_build_images=false
