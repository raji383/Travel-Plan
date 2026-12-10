# Travel-Plan Ansible Operations

```mermaid
flowchart LR
    Backup["Backup"] --> Snapshot["Timestamped snapshot"]
    Snapshot --> Restore["Isolated restore test"]
    Restore --> Validate["PostgreSQL + Neo4j validation"]
    Validate --> Activate["Production activation"]
    Activate --> Rollback["Volume rollback"]

    Snapshot -.-> Recovery["Independent recovery snapshot"]
```

Run all commands from `ci/ansible`. The inventory is local and uses the
rootless Docker daemon owned by the current user; no `sudo` is required.

## Architecture

- `verify-docker.yml` validates Docker CLI, Compose, and engine connectivity.
- `setup-docker.yml` performs non-destructive rootless Docker prerequisites
  verification.
- `deploy.yml` deploys `compose.prod.yaml`, waits for PostgreSQL and Neo4j
  readiness, and verifies the complete production service set. Direct
  playbook runs build the `:prod` application images from this checkout.
  Jenkins disables that build step and deploys its already-built, verified
  release images.
- `backup.yml` creates consistent normal backups in
  `~/backups/travel-plan/<timestamp>`.
- `recovery.yml` creates independent recovery snapshots in
  `~/recovery/travel-plan/<timestamp>` that are never subject to normal
  backup retention.
- `restore.yml` validates a selected snapshot, tests it in throwaway
  containers and volumes, activates new database volumes, and preserves
  the originals for rollback.
- `rollback.yml` invokes the `rollback` role, which restores the previous
  PostgreSQL and Neo4j volume names recorded during an activation.

## Inventory and variables

`inventory/hosts.ini` defines a local-only `localhost` target. Global variables
live in `inventory/group_vars/all.yml`. Secrets remain in the project `.env`
file and are never added to playbook variables or task output. `no_log` is used
for database dump and credential-sensitive operations.

Important Compose variables:

- `POSTGRES_DATA_VOLUME`: active PostgreSQL named volume.
- `NEO4J_DATA_VOLUME`: active Neo4j named volume.
- Database, application, JWT, Cloudinary, and admin secrets come from `.env`.

An activated restore updates `POSTGRES_DATA_VOLUME` and `NEO4J_DATA_VOLUME`
in `.env`. The Compose file uses the same variables consistently.

## Common commands

```sh
cd ci/ansible
ansible-inventory -i inventory/hosts.ini --list
ansible-playbook -i inventory/hosts.ini playbooks/verify-docker.yml
ansible-playbook -i inventory/hosts.ini playbooks/setup-docker.yml
ansible-playbook -i inventory/hosts.ini playbooks/deploy.yml
ansible-playbook -i inventory/hosts.ini playbooks/backup.yml
ansible-playbook -i inventory/hosts.ini playbooks/recovery.yml
ansible-playbook -i inventory/hosts.ini playbooks/restore.yml
ansible-playbook -i inventory/hosts.ini playbooks/rollback.yml
```

For every playbook, syntax and task-list checks are:

```sh
ansible-playbook -i inventory/hosts.ini --syntax-check playbooks/<name>.yml
ansible-playbook -i inventory/hosts.ini --list-tasks playbooks/<name>.yml
```

## Backup consistency

Normal and recovery snapshots stop application services before database work.
They wait for PostgreSQL with `pg_isready`, dump `pg_dumpall`, stop Neo4j,
dump both `system` and `neo4j`, then restart both databases and applications
using `block`/`always` logic. Neo4j readiness is checked with `cypher-shell`
against `system` and `neo4j`, not container state alone.

Normal backups retain seven timestamped directories. Retention only scans
`~/backups/travel-plan` and never removes `~/recovery/travel-plan`.

## Security and checksums

Snapshot directories are `0700`; PostgreSQL dumps and checksum manifests are
`0600`. Neo4j dumps are temporarily readable only for container loading and
then restored to `0600`. Credentials are read from Docker environment and are
never written to task output.

Neo4j dump and load operations use staging directories under `/tmp` when
host bind mounts are needed. This avoids host-home traversal restrictions
for the `7474:7474` Neo4j container user; protected snapshot directories are
copied back after each operation and staged files are removed.

Both snapshot types include SHA256 manifests:

- Normal backup: `checksums.sha256`
- Recovery snapshot: `SHA256SUMS`

Verify manually:

```sh
cd ~/backups/travel-plan/<timestamp>
sha256sum --check checksums.sha256
```

## Safe restoration

`restore.yml` prompts for a timestamp and exact confirmation
`RESTORE <timestamp>`. It also prompts for `normal` or `recovery`.

Before production activation, it verifies checksums and dump presence, restores
PostgreSQL and Neo4j into separate throwaway containers and volumes, validates
application databases, public tables, login roles, and Neo4j online databases,
then preserves the isolated test containers and volumes for evidence and
inspection.

PostgreSQL activation always uses a newly named volume. The original volume is
never removed and is preserved by Docker and recorded in a rollback file.
The selected volume is activated by `.env` before Compose starts PostgreSQL.

Neo4j likewise uses a newly named volume. The old volume is recorded and
preserved. The role loads `system.dump` and `neo4j.dump` offline before
starting the restored Neo4j service.

No restore should be run without a fresh backup or recovery snapshot and an
operator-approved maintenance window. The playbook is intentionally not
destructive to the original PostgreSQL volume.

## Rollback

After an activation, the restore source directory contains:

- `rollback-postgres-volume.txt`
- `rollback-neo4j-volume.txt`

`rollback.yml` reads those names, updates `.env`, recreates containers, waits
for PostgreSQL, and verifies Neo4j online databases. It does not delete the
restored volumes or the original volumes.

## Required dependencies

- Docker CLI and Compose v2
- Ansible 2.18 or newer
- `community.docker` collection
- `postgres:17-alpine`
- `neo4j:5.26.33-community`
- PostgreSQL and Neo4j client tools provided in the containers

Install or update the collection with:

```sh
ansible-galaxy collection install community.docker
```

## Idempotency

Direct playbook runs rebuild application images from the checkout so source
changes (including frontend Nginx configuration) are deployed. Jenkins passes
`deployment_build_images=false` and uses its verified release images instead.
Compose uses `build: never`; readiness and running-service checks are
verification-only.

## Known limitations

- A destructive PostgreSQL or Neo4j restore still requires explicit operator
  confirmation.
- Representative PostgreSQL row-level validation depends on application data
  being present; the restore role validates databases, roles, and public tables
  and should be extended with expected row checks for evaluation fixtures.
- Rollback is volume-based and assumes the original volumes remain present.
- Run restore only with a valid maintenance window; application traffic should
  already be stopped or redirected.
