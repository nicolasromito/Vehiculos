#!/bin/sh
# Se ejecuta UNA sola vez, cuando el volumen de PostgreSQL está vacío.
# Crea el usuario de migraciones y el usuario de la aplicación con permisos mínimos.
set -e

psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname "$POSTGRES_DB" \
  -v dbname="$POSTGRES_DB" \
  -v migrator_user="$DB_MIGRATION_USER" -v migrator_pass="$DB_MIGRATION_PASSWORD" \
  -v app_user="$DB_APP_USER" -v app_pass="$DB_APP_PASSWORD" <<'EOSQL'

CREATE ROLE :"migrator_user" LOGIN PASSWORD :'migrator_pass'
  NOSUPERUSER NOCREATEDB NOCREATEROLE;
CREATE ROLE :"app_user" LOGIN PASSWORD :'app_pass'
  NOSUPERUSER NOCREATEDB NOCREATEROLE;

-- Nadie se conecta a la base salvo los dos roles de la aplicación
REVOKE ALL ON DATABASE :"dbname" FROM PUBLIC;
GRANT CONNECT ON DATABASE :"dbname" TO :"migrator_user", :"app_user";

-- El usuario de migraciones es dueño del esquema; el de la app solo lo usa
ALTER SCHEMA public OWNER TO :"migrator_user";
REVOKE ALL ON SCHEMA public FROM PUBLIC;
GRANT USAGE ON SCHEMA public TO :"app_user";

-- Toda tabla que cree el usuario de migraciones queda accesible para la app (solo datos)
ALTER DEFAULT PRIVILEGES FOR ROLE :"migrator_user" IN SCHEMA public
  GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO :"app_user";
ALTER DEFAULT PRIVILEGES FOR ROLE :"migrator_user" IN SCHEMA public
  GRANT USAGE, SELECT ON SEQUENCES TO :"app_user";

EOSQL