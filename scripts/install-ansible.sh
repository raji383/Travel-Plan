#!/usr/bin/env bash
set -euo pipefail

# Install Ansible in a virtual environment owned by the current user.
LOCAL_BIN="${HOME}/.local/bin"
VENV_DIR="${HOME}/.local/share/travel-plan/ansible-venv"

if ! command -v python3 >/dev/null 2>&1; then
  echo "Error: python3 is required to install Ansible." >&2
  exit 1
fi

mkdir -p "${LOCAL_BIN}" "$(dirname "${VENV_DIR}")"
python3 -m venv "${VENV_DIR}"
"${VENV_DIR}/bin/python" -m pip install --upgrade pip
"${VENV_DIR}/bin/python" -m pip install 'ansible>=11'

# Expose the common Ansible commands without modifying system directories.
for command in ansible ansible-config ansible-doc ansible-galaxy ansible-inventory ansible-playbook ansible-pull ansible-vault; do
  target="${LOCAL_BIN}/${command}"
  if [[ -e "${target}" && ! -L "${target}" ]]; then
    echo "Error: ${target} already exists and is not a symlink; leaving it unchanged." >&2
    exit 1
  fi
  ln -sfn "${VENV_DIR}/bin/${command}" "${target}"
done

echo "Ansible is installed in ${VENV_DIR}."
if [[ ":${PATH}:" != *":${LOCAL_BIN}:"* ]]; then
  echo "Add ${LOCAL_BIN} to PATH, for example:"
  echo "  export PATH=\"\$HOME/.local/bin:\$PATH\""
  echo "Then reload your shell configuration or run that command in this terminal."
else
  echo "Run: ansible-playbook --version"
fi
