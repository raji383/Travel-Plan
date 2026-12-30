#!/bin/bash
set -e

create_db() {
  local db="$1" user="$2" pass="$3"
  psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname "$POSTGRES_DB" \
    -v db="$db" -v db_user="$user" -v db_pass="$pass" <<'EOSQL'
SELECT format('CREATE USER %I WITH PASSWORD %L', :'db_user', :'db_pass')
WHERE NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = :'db_user')
\gexec
SELECT format('CREATE DATABASE %I OWNER %I', :'db', :'db_user')
WHERE NOT EXISTS (SELECT 1 FROM pg_database WHERE datname = :'db')
\gexec
REVOKE ALL ON DATABASE :"db" FROM PUBLIC;
EOSQL
}

create_db travel_db  travel_user  "$TRAVEL_DB_PASSWORD"
create_db users_db   users_user   "$USERS_DB_PASSWORD"
create_db payment_db payment_user "$PAYMENT_DB_PASSWORD"
create_db feedback_db feedback_user "$FEEDBACK_DB_PASSWORD"
create_db reports_db reports_user "$REPORTS_DB_PASSWORD"
