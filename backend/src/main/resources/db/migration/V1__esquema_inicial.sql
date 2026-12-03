-- =====================================================================
-- V1: esquema inicial
-- =====================================================================

-- ---------------------------------------------------------------------
-- Usuarios
-- ---------------------------------------------------------------------
CREATE TABLE users (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    username        VARCHAR(50)  NOT NULL,
    password_hash   VARCHAR(255) NOT NULL,
    role            VARCHAR(20)  NOT NULL,
    enabled         BOOLEAN      NOT NULL DEFAULT TRUE,
    failed_attempts INTEGER      NOT NULL DEFAULT 0,
    locked_until    TIMESTAMPTZ,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ck_users_role CHECK (role IN ('ADMIN', 'USER')),
    CONSTRAINT ck_users_failed_attempts CHECK (failed_attempts >= 0)
);

-- Nombre de usuario único sin distinguir mayúsculas
CREATE UNIQUE INDEX uq_users_username_lower ON users (lower(username));

-- Solo puede existir UN administrador
CREATE UNIQUE INDEX uq_users_unico_admin ON users (role) WHERE role = 'ADMIN';

-- ---------------------------------------------------------------------
-- Vehículos
-- ---------------------------------------------------------------------
CREATE TABLE vehicles (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name            VARCHAR(120)  NOT NULL,
    year            INTEGER       NOT NULL,
    mileage         INTEGER       NOT NULL,
    fuel_type       VARCHAR(20)   NOT NULL,
    transmission    VARCHAR(20)   NOT NULL,
    price           NUMERIC(14,2) NOT NULL,
    currency        VARCHAR(3)    NOT NULL DEFAULT 'ARS',
    publication_url VARCHAR(2048) NOT NULL,
    available       BOOLEAN       NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT ck_vehicles_name CHECK (length(btrim(name)) > 0),
    CONSTRAINT ck_vehicles_year CHECK (year BETWEEN 1900 AND 2100),
    CONSTRAINT ck_vehicles_mileage CHECK (mileage BETWEEN 0 AND 2000000),
    CONSTRAINT ck_vehicles_fuel_type CHECK (
        fuel_type IN ('NAFTA', 'DIESEL', 'GNC', 'HIBRIDO', 'ELECTRICO', 'OTRO')),
    CONSTRAINT ck_vehicles_transmission CHECK (
        transmission IN ('MANUAL', 'AUTOMATICA', 'OTRA')),
    CONSTRAINT ck_vehicles_price CHECK (price >= 0),
    CONSTRAINT ck_vehicles_currency CHECK (currency IN ('ARS', 'USD')),
    CONSTRAINT ck_vehicles_publication_url CHECK (publication_url ~* '^https?://')
);

-- Catálogo público: disponibles, más recientes primero
CREATE INDEX idx_vehicles_available_created ON vehicles (available, created_at DESC);

-- ---------------------------------------------------------------------
-- Fotografías
-- ---------------------------------------------------------------------
CREATE TABLE vehicle_images (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    vehicle_id    BIGINT       NOT NULL REFERENCES vehicles (id) ON DELETE CASCADE,
    storage_key   VARCHAR(255) NOT NULL,
    display_order INTEGER      NOT NULL,
    is_primary    BOOLEAN      NOT NULL DEFAULT FALSE,
    width         INTEGER      NOT NULL,
    height        INTEGER      NOT NULL,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_vehicle_images_storage_key UNIQUE (storage_key),
    -- Se verifica al final de la transacción, para poder reordenar varias fotos a la vez
    CONSTRAINT uq_vehicle_images_order UNIQUE (vehicle_id, display_order)
        DEFERRABLE INITIALLY DEFERRED,
    CONSTRAINT ck_vehicle_images_order CHECK (display_order >= 0),
    CONSTRAINT ck_vehicle_images_size CHECK (width > 0 AND height > 0)
);

-- Una sola foto principal por vehículo
CREATE UNIQUE INDEX uq_vehicle_images_primary
    ON vehicle_images (vehicle_id) WHERE is_primary;

-- ---------------------------------------------------------------------
-- Auditoría de operaciones administrativas
-- ---------------------------------------------------------------------
CREATE TABLE audit_log (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id     BIGINT      REFERENCES users (id),
    action      VARCHAR(50) NOT NULL,
    entity_type VARCHAR(50),
    entity_id   BIGINT,
    ip_address  VARCHAR(45),
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_audit_log_created ON audit_log (created_at DESC);

-- ---------------------------------------------------------------------
-- Permisos mínimos para el usuario de la aplicación
-- (el resto de las tablas ya recibió SELECT/INSERT/UPDATE/DELETE por defecto)
-- ---------------------------------------------------------------------
REVOKE UPDATE, DELETE ON audit_log FROM ${app_user};   -- bitácora: solo agregar y leer
REVOKE DELETE ON users FROM ${app_user};               -- la app no borra usuarios
REVOKE ALL ON flyway_schema_history FROM ${app_user};  -- historial de migraciones intocable