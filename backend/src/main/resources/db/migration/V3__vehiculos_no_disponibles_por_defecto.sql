-- Un vehiculo nuevo nace NO disponible (lo publica el administrador).
-- Alinea la base con VehicleService, que ya lo crea asi. No cambia filas existentes.
ALTER TABLE vehicles ALTER COLUMN available SET DEFAULT FALSE;
