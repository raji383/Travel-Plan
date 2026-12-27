#!/usr/bin/env bash
set -euo pipefail

# Install Ansible in a virtual environment owned by the current user.
LOCAL_BIN="${HOME}/.local/bin"
VENV_DIR="${HOME}/.local/share/travel-plan/ansible-venv"
PYTHON_BIN="${PYTHON_BIN:-python3}"

if ! command -v "${PYTHON_BIN}" >/dev/null 2>&1; then
  echo "Error: python3 is required to install Ansible." >&2
  exit 1
fi

mkdir -p "${LOCAL_BIN}" "$(dirname "${VENV_DIR}")"

bootstrap_pip() {
  local venv_python="$1"
  local tmp_dir get_pip

  if "${venv_python}" -m ensurepip --upgrade >/dev/null 2>&1; then
    return 0
  fi

  tmp_dir="$(mktemp -d)"
  get_pip="${tmp_dir}/get-pip.py"
  echo "ensurepip is unavailable; bootstrapping pip with get-pip.py." >&2
  "${PYTHON_BIN}" - "${get_pip}" <<'PY'
import sys
import urllib.request

with urllib.request.urlopen("https://bootstrap.pypa.io/get-pip.py", timeout=60) as response:
    with open(sys.argv[1], "wb") as output:
        output.write(response.read())
PY
  "${venv_python}" "${get_pip}"
  rm -rf "${tmp_dir}"
}

if [[ ! -x "${VENV_DIR}/bin/ansible-playbook" ]]; then
  rm -rf "${VENV_DIR}"
  if ! "${PYTHON_BIN}" -m venv "${VENV_DIR}" >/dev/null 2>&1; then
    rm -rf "${VENV_DIR}"
    "${PYTHON_BIN}" -m venv --without-pip "${VENV_DIR}"
    bootstrap_pip "${VENV_DIR}/bin/python"
  fi

  if ! "${VENV_DIR}/bin/python" -m pip --version >/dev/null 2>&1; then
    bootstrap_pip "${VENV_DIR}/bin/python"
  fi

  "${VENV_DIR}/bin/python" -m pip install --upgrade pip
  "${VENV_DIR}/bin/python" -m pip install 'ansible>=11'
fi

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
