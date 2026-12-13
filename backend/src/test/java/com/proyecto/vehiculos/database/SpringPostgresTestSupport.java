package com.proyecto.vehiculos.database;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * Base para los tests @SpringBootTest que necesitan base de datos: en lugar de la base de
 * desarrollo y del .env, Spring usa el PostgreSQL descartable. La aplicacion se conecta con
 * el usuario de permisos minimos y Flyway con el migrador, igual que en desarrollo.
 */
public abstract class SpringPostgresTestSupport extends PostgresTestSupport {

    @DynamicPropertySource
    public static void propiedadesDelEntorno(DynamicPropertyRegistry registro) {
        registro.add("spring.datasource.url", PostgresTestSupport::jdbcUrl);
        registro.add("spring.datasource.username", () -> APP);
        registro.add("spring.datasource.password", () -> CLAVE_APP);

        registro.add("spring.flyway.user", () -> MIGRADOR);
        registro.add("spring.flyway.password", () -> CLAVE_MIGRADOR);
        registro.add("spring.flyway.placeholders.app_user", () -> APP);

        // Valores de relleno que cumplen las validaciones de StorageProperties.
        // Nadie se conecta a ese endpoint: los tests simulan el almacenamiento.
        registro.add("app.storage.endpoint", () -> "http://localhost:9");
        registro.add("app.storage.region", () -> "us-east-1");
        registro.add("app.storage.bucket", () -> "bucket-de-prueba");
        registro.add("app.storage.access-key-id", () -> "clave-de-prueba");
        registro.add("app.storage.secret-access-key", () -> "secreto-de-prueba");
        registro.add("app.storage.public-base-url", () -> "https://cdn.test");
    }
}