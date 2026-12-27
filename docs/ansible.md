# Travel-Plan Ansible Operations

Run commands from `ci/ansible`. On the VM, use `sudo` for Docker and Ansible
commands that need to control the rootful Docker daemon.

## Architecture

- `verify-docker.yml` validates Docker CLI, Compose, and engine connectivity.
- `setup-docker.yml` verifies the Docker prerequisites for the local host.
- `deploy.yml` deploys `compose.prod.yaml`, waits for PostgreSQL and Neo4j
  readiness, and verifies the complete production service set.

Direct playbook runs build the `:prod` application images from this checkout.
Jenkins disables that build step and deploys already-built, verified release
images.

Compose and its bind-mounted runtime files are staged on the SSH target under
`/home/azraji/travel-plan-runtime`. This keeps container mounts valid after
Jenkins cleans the checkout and lets the host Docker daemon resolve bind-mount
paths. The directory contains the production `.env` and frontend certificates;
keep it restricted and do not remove it while the stack is deployed.

## Inventory and variables

`inventory/hosts.ini` connects over SSH to the local VM host as `azraji`
(`127.0.0.1:22`). From the Jenkins container, SSH uses the persistent key at
`/var/jenkins_home/.ssh/id_ed25519`; its public key must be in the target
user's `~/.ssh/authorized_keys`. Global variables live in
`inventory/group_vars/all.yml`. Secrets remain in the project `.env` file and
are never added to playbook variables or task output.

To prepare SSH access from Jenkins, run inside the Jenkins container:

```sh
docker exec -u jenkins jenkins ssh-keygen -t ed25519 \
  -N '' -f /var/jenkins_home/.ssh/id_ed25519
docker exec -u jenkins jenkins cat /var/jenkins_home/.ssh/id_ed25519.pub
```

Append that public key to `/home/azraji/.ssh/authorized_keys` on the VM. The
deployment script refreshes the loopback host key in Jenkins's `known_hosts`
before running Ansible, so no separate `ssh-keyscan` step is required. To record
it manually instead:

```sh
docker exec -u jenkins jenkins ssh-keyscan -p 22 127.0.0.1 \
  > /var/jenkins_home/.ssh/known_hosts
```

## Common commands

```sh
cd ci/ansible
ansible-inventory -i inventory/hosts.ini --list
ansible-playbook -i inventory/hosts.ini playbooks/verify-docker.yml
ansible-playbook -i inventory/hosts.ini playbooks/setup-docker.yml
ansible-playbook -i inventory/hosts.ini --syntax-check playbooks/deploy.yml
ansible-playbook -i inventory/hosts.ini playbooks/deploy.yml
```

For each playbook, syntax and task-list checks are:

```sh
ansible-playbook -i inventory/hosts.ini --syntax-check playbooks/<name>.yml
ansible-playbook -i inventory/hosts.ini --list-tasks playbooks/<name>.yml
```

## Required dependencies

- Docker CLI and Compose v2
- Ansible 2.18 or newer
- `community.docker` collection
- PostgreSQL and Neo4j client tools provided in the containers

Install or update the collection with:

```sh
ansible-galaxy collection install community.docker
```

## Idempotency

The Docker and deployment playbooks are safe to re-run. Direct deployment
rebuilds application images from the checkout. Jenkins passes
`deployment_build_images=false` and uses the verified release images instead.
Compose uses `build: never`; readiness and running-service checks verify the
deployed stack.
