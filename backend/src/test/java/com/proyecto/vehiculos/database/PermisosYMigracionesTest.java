package com.proyecto.vehiculos.database;

import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

/** Migraciones de Flyway y permisos del usuario de la aplicacion, contra PostgreSQL real. */
class PermisosYMigracionesTest extends PostgresTestSupport {

    /** SQLSTATE de PostgreSQL: insufficient_privilege. */
    private static final String SIN_PERMISO = "42501";

    private static final String INSERTAR_VEHICULO = """
            INSERT INTO vehicles (name, year, mileage, fuel_type, transmission,
                                  price, currency, publication_url)
            VALUES ('Fiat Cronos', 2022, 45000, 'NAFTA', 'MANUAL',
                    18500000.00, 'ARS', 'https://ejemplo.com/a')
            """;

    @Test
    void flywayAplicoLasMigracionesSinErrores() throws Exception {
        List<String> versiones = new ArrayList<>();
        try (Connection c = comoMigrador();
             Statement s = c.createStatement();
             ResultSet r = s.executeQuery("""
                     SELECT version, success FROM flyway_schema_history
                     WHERE version IS NOT NULL ORDER BY installed_rank
                     """)) {
            while (r.next()) {
                assertThat(r.getBoolean("success")).isTrue();
                versiones.add(r.getString("version"));
            }
        }

        assertThat(versiones).startsWith("1", "2");
    }

    @Test
    void existenLasTablasDelModelo() throws Exception {
        List<String> tablas = new ArrayList<>();
        try (Connection c = comoMigrador();
             Statement s = c.createStatement();
             ResultSet r = s.executeQuery(
                     "SELECT table_name FROM information_schema.tables WHERE table_schema = 'public'")) {
            while (r.next()) {
                tablas.add(r.getString("table_name"));
            }
        }

        assertThat(tablas).contains("users", "vehicles", "vehicle_images", "audit_log", "storage_cleanup");
    }

    @Test
    void laAppPuedeAgregarVehiculosYRegistrosDeAuditoria() throws Exception {
        try (Connection c = comoApp()) {
            c.setAutoCommit(false);
            try (Statement s = c.createStatement()) {
                assertThat(s.executeUpdate(INSERTAR_VEHICULO)).isEqualTo(1);
                assertThat(s.executeUpdate("INSERT INTO audit_log (action) VALUES ('PRUEBA')")).isEqualTo(1);
            } finally {
                c.rollback(); // no deja datos
            }
        }
    }

    @Test
    void laAppNoPuedeHacerLoQueSoloElMigradorHace() {
        List<String> prohibidas = List.of(
                "DELETE FROM users WHERE id = -1",                      // la app no borra usuarios
                "UPDATE audit_log SET action = 'X' WHERE id = -1",      // la bitacora no se edita
                "DELETE FROM audit_log WHERE id = -1",                  // ni se borra
                "SELECT * FROM flyway_schema_history",                  // historial intocable
                "CREATE TABLE intruso (id integer)",                    // sin DDL
                "ALTER TABLE vehicles ADD COLUMN intruso integer",
                "DROP TABLE vehicles");

        for (String sql : prohibidas) {
            assertThat(sqlStateComoApp(sql)).as(sql).isEqualTo(SIN_PERMISO);
        }
    }

    /** Ejecuta la sentencia como la app y devuelve el SQLSTATE con el que la base la rechazo. */
    private static String sqlStateComoApp(String sql) {
        Throwable error = catchThrowable(() -> {
            try (Connection c = comoApp(); Statement s = c.createStatement()) {
                s.execute(sql);
            }
        });
        assertThat(error).as("la base debia rechazar: " + sql).isInstanceOf(SQLException.class);
        return ((SQLException) error).getSQLState();
    }
}