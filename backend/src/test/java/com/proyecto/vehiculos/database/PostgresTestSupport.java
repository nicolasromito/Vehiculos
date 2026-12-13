package com.proyecto.vehiculos.database;

import org.flywaydb.core.Flyway;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.MountableFile;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Map;

/**
 * PostgreSQL 17 descartable para pruebas de base de datos. Se levanta una sola vez por
 * ejecucion (Testcontainers lo elimina al terminar), crea los mismos roles que
 * docker/postgres/init/01-roles.sh y aplica las migraciones de Flyway con el usuario
 * migrador, igual que en desarrollo. No toca la base de desarrollo.
 */
public abstract class PostgresTestSupport {

    public static final String MIGRADOR = "migrador_test";
    public static final String CLAVE_MIGRADOR = "clave-migrador-de-prueba";
    public static final String APP = "app_test";
    public static final String CLAVE_APP = "clave-app-de-prueba";

    private static final PostgreSQLContainer POSTGRES;

    static {
        // Maven ejecuta los tests desde la carpeta backend.
        Path script = Path.of("..", "docker", "postgres", "init", "01-roles.sh")
                .toAbsolutePath().normalize();
        if (!Files.isRegularFile(script)) {
            throw new IllegalStateException("No se encontro " + script
                    + ". Ejecuta los tests desde la carpeta backend.");
        }

        POSTGRES = new PostgreSQLContainer("postgres:17-alpine")
                .withDatabaseName("vehiculos_test")
                .withUsername("postgres_test")
                .withPassword("clave-admin-de-prueba")
                .withEnv("DB_MIGRATION_USER", MIGRADOR)
                .withEnv("DB_MIGRATION_PASSWORD", CLAVE_MIGRADOR)
                .withEnv("DB_APP_USER", APP)
                .withEnv("DB_APP_PASSWORD", CLAVE_APP)
                .withCopyFileToContainer(MountableFile.forHostPath(script),
                        "/docker-entrypoint-initdb.d/01-roles.sh");
        POSTGRES.start();

        Flyway.configure()
                .dataSource(POSTGRES.getJdbcUrl(), MIGRADOR, CLAVE_MIGRADOR)
                .locations("classpath:db/migration")
                .placeholders(Map.of("app_user", APP))
                .load()
                .migrate();
    }

    /** URL JDBC del contenedor (el puerto cambia en cada ejecucion). */
    public static String jdbcUrl() {
        return POSTGRES.getJdbcUrl();
    }

    /** Conexion como la aplicacion: el usuario de permisos minimos. */
    public static Connection comoApp() throws SQLException {
        return DriverManager.getConnection(POSTGRES.getJdbcUrl(), APP, CLAVE_APP);
    }

    /** Conexion como el usuario de migraciones (dueno del esquema). */
    public static Connection comoMigrador() throws SQLException {
        return DriverManager.getConnection(POSTGRES.getJdbcUrl(), MIGRADOR, CLAVE_MIGRADOR);
    }
}