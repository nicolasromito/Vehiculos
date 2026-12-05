package com.proyecto.vehiculos.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/** Documentación de la API. Solo existe en el perfil de desarrollo. */
@Configuration
@Profile("dev")
public class OpenApiConfig {

    @Bean
    OpenAPI openApi() {
        return new OpenAPI().info(new Info()
                .title("API de vehículos")
                .version("v1")
                .description("Catálogo público de vehículos y administración privada. "
                        + "Los endpoints /api/admin requieren sesión de administrador y token CSRF: "
                        + "para probarlos usá curl o el panel, no el botón \"Try it out\"."));
    }
}