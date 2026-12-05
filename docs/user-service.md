# User service database migration

The user service currently uses Hibernate schema updates and does not have
Flyway or Liquibase configured. Before deploying the account-deactivation
change, run `src/main/resources/db/manual/001_add_enabled_to_users.sql` against
the `users_db` PostgreSQL database. The script sets existing accounts to
enabled, then applies the database default and `NOT NULL` constraint.

For a local Docker Compose database, run from the repository root:

```sh
docker compose exec -T postgres sh -c 'psql -U "$POSTGRES_USER" -d users_db' \
  < backend/users/src/main/resources/db/manual/001_add_enabled_to_users.sql
```

Configure both `ADMIN_EMAIL` and `ADMIN_PASSWORD` to seed an admin account.
Set neither to skip admin seeding. The password must contain at least 12
characters and no more than 72 UTF-8 bytes.
Configure `JWT_SECRET` with the same value for the User Service and API Gateway.

## Admin account lifecycle

All `/api/users` endpoints require an `ADMIN` JWT. `DELETE /api/users/{id}`
remains available as a compatibility alias for deactivation; explicit
operations are `PATCH /api/users/{id}/deactivate` and
`PATCH /api/users/{id}/reactivate`. They return `204` on success and `409` if
the account is already in the requested state or deactivation would remove the
last active admin. The API Gateway validates the JWT and supplies the trusted
identity headers. Do not publish the user service port; expose the Gateway
instead.
