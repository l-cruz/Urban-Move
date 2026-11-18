#!/bin/bash
# Crea una base de datos por microservicio (database-per-service) en el primer arranque de Postgres.
# Variable: POSTGRES_MULTIPLE_DATABASES=identity,profiles,... (separadas por comas).
# Además aplica el DDL de los data marts en la base "datamarts" (montado en /datamarts).
set -euo pipefail

create_database() {
  local db=$1
  echo "  -> creando base de datos '$db'"
  psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname postgres <<-EOSQL
    SELECT 'CREATE DATABASE "$db" OWNER "$POSTGRES_USER"'
    WHERE NOT EXISTS (SELECT FROM pg_database WHERE datname = '$db')\gexec
EOSQL
}

if [ -n "${POSTGRES_MULTIPLE_DATABASES:-}" ]; then
  echo "Creando bases de datos: $POSTGRES_MULTIPLE_DATABASES"
  for db in $(echo "$POSTGRES_MULTIPLE_DATABASES" | tr ',' ' '); do
    create_database "$db"
  done
fi

# Data marts: el orden importa (la vista de demanda usa la tabla de flota).
if [ -d /datamarts ]; then
  for mart in fleet demand rides maintenance; do
    if [ -f "/datamarts/$mart/ddl.sql" ]; then
      echo "  -> aplicando DDL del data mart '$mart'"
      psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname datamarts -f "/datamarts/$mart/ddl.sql"
    fi
  done
fi
echo "Inicialización de Postgres terminada."
