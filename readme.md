# Travel-Plan

## Disaster Recovery

The detailed Ansible operations guide is in [docs/ansible.md](docs/ansible.md).

### Backup

Run normal backups from `ci/ansible`:

```sh
ansible-playbook -i inventory/hosts.ini playbooks/backup.yml
```

Normal snapshots are stored in `~/backups/travel-plan/<timestamp>` and contain:

- `postgres-all.sql`
- `neo4j/system.dump`
- `neo4j/neo4j.dump`
- `checksums.sha256`

Independent recovery snapshots are stored in
`~/recovery/travel-plan/<timestamp>` and contain `SHA256SUMS`.

### Isolated restore test

Restore testing is isolated and does not attach to the production volumes:

```sh
cd ci/ansible
ansible-playbook -i inventory/hosts.ini playbooks/restore.yml
```

Enter the backup timestamp, then enter exactly `RESTORE <timestamp>`. Select
`normal` or `recovery`. The playbook validates checksums, restores into
isolated containers and volumes, verifies PostgreSQL databases/tables/roles
and Neo4j online databases, and preserves the isolated test resources.
Production database volumes are not used during this validation stage.

### Production activation and rollback

Production activation is only reached after the exact restore confirmation and
isolated validation. It creates new PostgreSQL and Neo4j volumes, records the
active original volume names in the selected snapshot, updates `.env`, and
starts the restored services. It never deletes or prunes Docker volumes.

After an activation, roll back with:

```sh
cd ci/ansible
ansible-playbook -i inventory/hosts.ini playbooks/rollback.yml
```

Enter the original restore timestamp and exact `ROLLBACK <timestamp>`
confirmation. Rollback switches Compose back to the original named volumes.

### Safety checks

- Never run `docker compose down -v` or prune volumes.
- Never delete the production PostgreSQL or Neo4j volume.
- Verify checksums before restore:

  ```sh
  cd ~/backups/travel-plan/<timestamp>
  sha256sum --check checksums.sha256
  ```

- Keep `.env` and database dumps private with `0600` or stricter permissions.
- Use a maintenance window and stop application traffic before production
  activation.