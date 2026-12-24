#!/bin/bash
set -e

create_db() {
  local db="$1" user="$2" pass="$3"
  psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname "$POSTGRES_DB" <<EOSQL
CREATE USER ${user} WITH PASSWORD '${pass}';
CREATE DATABASE ${db} OWNER ${user};
REVOKE ALL ON DATABASE ${db} FROM PUBLIC;
EOSQL
}

create_db travel_db  travel_user  "$TRAVEL_DB_PASSWORD"
create_db users_db   users_user   "$USERS_DB_PASSWORD"
create_db payment_db payment_user "$PAYMENT_DB_PASSWORD"
create_db feedback_db feedback_user "$FEEDBACK_DB_PASSWORD"
