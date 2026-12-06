-- =====================================================================
-- V2: cola de limpieza de archivos del almacenamiento
-- =====================================================================
-- Archivos que hay que borrar del almacenamiento (Supabase) y todavía no se borraron.
-- La app inserta una fila acá en la MISMA transacción que borra las filas de la base,
-- y un job reintenta hasta lograr el borrado. Así no quedan archivos huérfanos.

CREATE TABLE storage_cleanup (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    kind            VARCHAR(6)   NOT NULL,                  -- KEY: un archivo / PREFIX: una carpeta
    target          VARCHAR(255) NOT NULL,                  -- clave o prefijo a borrar
    attempts        INTEGER      NOT NULL DEFAULT 0,
    last_error      VARCHAR(200),                           -- solo el tipo de error, sin detalles del proveedor
    next_attempt_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ck_storage_cleanup_kind CHECK (kind IN ('KEY', 'PREFIX')),
    CONSTRAINT ck_storage_cleanup_attempts CHECK (attempts >= 0),
    -- Mismas reglas que S3StorageService: nunca puede apuntar fuera de vehicles/
    CONSTRAINT ck_storage_cleanup_target CHECK (
        target ~ '^vehicles/[A-Za-z0-9/_.-]+$'
        AND target NOT LIKE '%..%'
        AND target NOT LIKE '%//%'),
    -- Un PREFIX termina en '/', un KEY no
    CONSTRAINT ck_storage_cleanup_shape CHECK (
        (kind = 'PREFIX' AND target LIKE '%/')
        OR (kind = 'KEY' AND target NOT LIKE '%/'))
);

-- Una sola tarea pendiente por archivo o carpeta
CREATE UNIQUE INDEX uq_storage_cleanup_target ON storage_cleanup (kind, target);

-- El job busca lo que ya toca reintentar
CREATE INDEX idx_storage_cleanup_next ON storage_cleanup (next_attempt_at);

-- La app necesita leer, agregar, actualizar (reintentos) y borrar (tarea cumplida)
GRANT SELECT, INSERT, UPDATE, DELETE ON storage_cleanup TO ${app_user};