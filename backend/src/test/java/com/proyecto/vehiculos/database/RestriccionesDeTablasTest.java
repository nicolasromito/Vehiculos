package com.proyecto.vehiculos.database;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Restricciones del esquema (V1) contra PostgreSQL real, ejecutadas como la aplicacion. */
class RestriccionesDeTablasTest extends PostgresTestSupport {

    // SQLSTATE de PostgreSQL
    private static final String CHECK = "23514";
    private static final String UNICO = "23505";
    private static final String CLAVE_FORANEA = "23503";
    private static final String NO_NULO = "23502";
    private static final String FUERA_DE_RANGO = "22003";

    private record Caso(String columna, String valorSql, String sqlState) {
    }

    @FunctionalInterface
    private interface Escenario {
        void ejecutar(Statement s) throws SQLException;
    }

    /**
     * Ejecuta el escenario como la app, en una transaccion que SIEMPRE se revierte.
     * Devuelve el SQLSTATE del rechazo, o null si la base acepto todo.
     */
    private static String sqlStateDe(Escenario escenario) throws SQLException {
        try (Connection c = comoApp()) {
            c.setAutoCommit(false);
            try (Statement s = c.createStatement()) {
                escenario.ejecutar(s);
                return null;
            } catch (SQLException e) {
                return e.getSQLState();
            } finally {
                c.rollback();
            }
        }
    }

    // ------------------------------------------------------------------ usuarios

    private static String usuario(String nombre, String rol) {
        return "INSERT INTO users (username, password_hash, role) VALUES ('"
                + nombre + "', 'hash-de-prueba', '" + rol + "')";
    }

    @Test
    void soloPuedeExistirUnAdministrador() throws Exception {
        assertThat(sqlStateDe(s -> {
            s.execute(usuario("admin1", "ADMIN"));
            s.execute(usuario("admin2", "ADMIN"));
        })).isEqualTo(UNICO);
    }

    @Test
    void unAdministradorYUnUsuarioComunConviven() throws Exception {
        assertThat(sqlStateDe(s -> {
            s.execute(usuario("admin1", "ADMIN"));
            s.execute(usuario("usuario1", "USER"));
        })).isNull();
    }

    @Test
    void elNombreDeUsuarioEsUnicoSinImportarMayusculas() throws Exception {
        assertThat(sqlStateDe(s -> {
            s.execute(usuario("Juan", "USER"));
            s.execute(usuario("JUAN", "USER"));
        })).isEqualTo(UNICO);
    }

    @Test
    void rechazaRolesInvalidosEIntentosFallidosNegativos() throws Exception {
        assertThat(sqlStateDe(s -> s.execute(usuario("x", "SUPERADMIN")))).isEqualTo(CHECK);
        assertThat(sqlStateDe(s -> s.execute(
                "INSERT INTO users (username, password_hash, role, failed_attempts) "
                        + "VALUES ('x', 'h', 'USER', -1)"))).isEqualTo(CHECK);
    }

    // ----------------------------------------------------------------- vehiculos

    /** INSERT de un vehiculo valido donde UNA columna toma el valor indicado. */
    private static String insertarVehiculoCon(String columna, String valorSql) {
        Map<String, String> v = new LinkedHashMap<>();
        v.put("name", "'Fiat Cronos'");
        v.put("year", "2022");
        v.put("mileage", "45000");
        v.put("fuel_type", "'NAFTA'");
        v.put("transmission", "'MANUAL'");
        v.put("price", "18500000.00");
        v.put("currency", "'ARS'");
        v.put("publication_url", "'https://ejemplo.com/a'");
        v.put(columna, valorSql);
        return "INSERT INTO vehicles (" + String.join(", ", v.keySet()) + ") VALUES ("
                + String.join(", ", v.values()) + ")";
    }

    private static long insertarVehiculo(Statement s) throws SQLException {
        try (ResultSet r = s.executeQuery(insertarVehiculoCon("name", "'Fiat Cronos'") + " RETURNING id")) {
            r.next();
            return r.getLong(1);
        }
    }

    @Test
    void rechazaVehiculosInvalidos() throws Exception {
        List<Caso> rechazados = List.of(
                new Caso("year", "1899", CHECK),
                new Caso("year", "2101", CHECK),
                new Caso("mileage", "-1", CHECK),
                new Caso("mileage", "2000001", CHECK),
                new Caso("price", "-1", CHECK),
                new Caso("price", "1000000000000", FUERA_DE_RANGO),
                new Caso("fuel_type", "'GASOIL'", CHECK),
                new Caso("transmission", "'CVT'", CHECK),
                new Caso("currency", "'EUR'", CHECK),
                new Caso("name", "'   '", CHECK),
                new Caso("name", "NULL", NO_NULO),
                new Caso("publication_url", "'ftp://ejemplo.com'", CHECK),
                new Caso("publication_url", "'javascript:alert(1)'", CHECK),
                new Caso("publication_url", "'//ejemplo.com'", CHECK));

        for (Caso caso : rechazados) {
            String sql = insertarVehiculoCon(caso.columna(), caso.valorSql());
            assertThat(sqlStateDe(s -> s.execute(sql)))
                    .as(caso.columna() + " = " + caso.valorSql())
                    .isEqualTo(caso.sqlState());
        }
    }

    @Test
    void aceptaLosValoresLimiteValidos() throws Exception {
        List<Caso> aceptados = List.of(
                new Caso("year", "1900", null),
                new Caso("year", "2100", null),
                new Caso("mileage", "0", null),
                new Caso("mileage", "2000000", null),
                new Caso("price", "0", null),
                new Caso("price", "999999999999.99", null),
                new Caso("fuel_type", "'ELECTRICO'", null),
                new Caso("transmission", "'AUTOMATICA'", null),
                new Caso("currency", "'USD'", null),
                new Caso("publication_url", "'http://ejemplo.com'", null),
                new Caso("publication_url", "'HTTPS://EJEMPLO.COM/A'", null));

        for (Caso caso : aceptados) {
            String sql = insertarVehiculoCon(caso.columna(), caso.valorSql());
            assertThat(sqlStateDe(s -> s.execute(sql)))
                    .as(caso.columna() + " = " + caso.valorSql())
                    .isNull();
        }
    }

    @Test
    void elPrecioGuardaLosCentavosSinErrorDeRedondeo() throws Exception {
        try (Connection c = comoApp()) {
            c.setAutoCommit(false);
            try (Statement s = c.createStatement()) {
                s.executeUpdate(insertarVehiculoCon("price", "19999.99"));
                try (ResultSet r = s.executeQuery("SELECT price FROM vehicles WHERE price = 19999.99")) {
                    assertThat(r.next()).isTrue();
                    assertThat(r.getBigDecimal("price")).isEqualByComparingTo(new BigDecimal("19999.99"));
                }
            } finally {
                c.rollback();
            }
        }
    }

    // ------------------------------------------------------------------- fotos

    private static String foto(long vehiculoId, String clave, int orden, boolean principal) {
        return "INSERT INTO vehicle_images (vehicle_id, storage_key, display_order, is_primary, width, height) "
                + "VALUES (" + vehiculoId + ", '" + clave + "', " + orden + ", " + principal + ", 1600, 1200)";
    }

    @Test
    void soloUnaFotoPrincipalPorVehiculo() throws Exception {
        assertThat(sqlStateDe(s -> {
            long id = insertarVehiculo(s);
            s.execute(foto(id, "vehicles/1/a/large.webp", 0, true));
            s.execute(foto(id, "vehicles/1/b/large.webp", 1, true));
        })).isEqualTo(UNICO);
    }

    @Test
    void cadaVehiculoPuedeTenerSuPropiaFotoPrincipal() throws Exception {
        assertThat(sqlStateDe(s -> {
            long a = insertarVehiculo(s);
            long b = insertarVehiculo(s);
            s.execute(foto(a, "vehicles/1/a/large.webp", 0, true));
            s.execute(foto(b, "vehicles/2/a/large.webp", 0, true));
        })).isNull();
    }

    @Test
    void laClaveDeAlmacenamientoEsUnica() throws Exception {
        assertThat(sqlStateDe(s -> {
            long id = insertarVehiculo(s);
            s.execute(foto(id, "vehicles/1/a/large.webp", 0, false));
            s.execute(foto(id, "vehicles/1/a/large.webp", 1, false));
        })).isEqualTo(UNICO);
    }

    @Test
    void laPosicionRepetidaSeRechazaAlVerificarLaTransaccion() throws Exception {
        // La restriccion es DEFERRABLE: se comprueba al final, o al forzarla con SET CONSTRAINTS.
        assertThat(sqlStateDe(s -> {
            long id = insertarVehiculo(s);
            s.execute(foto(id, "vehicles/1/a/large.webp", 0, false));
            s.execute(foto(id, "vehicles/1/b/large.webp", 0, false));
            s.execute("SET CONSTRAINTS ALL IMMEDIATE");
        })).isEqualTo(UNICO);
    }

    @Test
    void sePuedenIntercambiarPosicionesEnUnaSolaTransaccion() throws Exception {
        assertThat(sqlStateDe(s -> {
            long id = insertarVehiculo(s);
            s.execute(foto(id, "vehicles/1/a/large.webp", 0, false));
            s.execute(foto(id, "vehicles/1/b/large.webp", 1, false));
            s.execute("UPDATE vehicle_images SET display_order = 1 - display_order WHERE vehicle_id = " + id);
            s.execute("SET CONSTRAINTS ALL IMMEDIATE");
        })).isNull();
    }

    @Test
    void rechazaMedidasYPosicionesInvalidas() throws Exception {
        assertThat(sqlStateDe(s -> {
            long id = insertarVehiculo(s);
            s.execute("INSERT INTO vehicle_images (vehicle_id, storage_key, display_order, width, height) "
                    + "VALUES (" + id + ", 'vehicles/1/a/large.webp', 0, 0, 1200)");
        })).isEqualTo(CHECK);

        assertThat(sqlStateDe(s -> {
            long id = insertarVehiculo(s);
            s.execute(foto(id, "vehicles/1/a/large.webp", -1, false));
        })).isEqualTo(CHECK);
    }

    @Test
    void unaFotoNoPuedeApuntarAUnVehiculoInexistente() throws Exception {
        assertThat(sqlStateDe(s -> s.execute(foto(999_999_999L, "vehicles/9/a/large.webp", 0, false))))
                .isEqualTo(CLAVE_FORANEA);
    }

    @Test
    void borrarUnVehiculoBorraSusFotos() throws Exception {
        assertThat(sqlStateDe(s -> {
            long id = insertarVehiculo(s);
            s.execute(foto(id, "vehicles/1/a/large.webp", 0, true));
            s.execute(foto(id, "vehicles/1/b/large.webp", 1, false));
            s.execute("DELETE FROM vehicles WHERE id = " + id);
            try (ResultSet r = s.executeQuery("SELECT count(*) FROM vehicle_images WHERE vehicle_id = " + id)) {
                r.next();
                assertThat(r.getInt(1)).isZero();
            }
        })).isNull();
    }
}