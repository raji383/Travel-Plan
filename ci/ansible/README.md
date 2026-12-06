# Database backup and restore

Run Ansible commands from `ci/ansible`:

```sh
ansible-playbook playbooks/backup.yml
ansible-playbook playbooks/restore.yml
```

The restore playbook asks for a timestamp under `~/backups/travel-plan`, checks
the backup manifest and all three dump files, then requires the exact response
`RESTORE <timestamp>` before changing anything. It replaces the PostgreSQL data
volume and overwrites the Neo4j `system` and `neo4j` databases. Do not remove or
edit a selected backup while restore is running.

Restore only accepts backups created with the checksum manifest. Create a fresh
backup with `playbooks/backup.yml` if the selected timestamp has no
`checksums.sha256` file.
