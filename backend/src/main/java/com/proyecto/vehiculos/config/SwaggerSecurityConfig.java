package com.proyecto.vehiculos.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Solo en desarrollo: deja ver la documentación de la API sin iniciar sesión.
 * Solo atiende las rutas de Swagger y solo permite lecturas (GET); todo lo demás lo deniega.
 * En producción esta clase no existe, y la cadena principal deniega esas rutas.
 */
@Configuration
@Profile("dev")
public class SwaggerSecurityConfig {

    @Bean
    @Order(1)
    SecurityFilterChain swaggerFilterChain(HttpSecurity http) throws Exception {
        http
            .securityMatcher("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html")
            .authorizeHttpRequests(auth -> auth
                .requestMatchers(HttpMethod.GET, "/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                .anyRequest().denyAll())
            .csrf(AbstractHttpConfigurer::disable)   // solo GET: no hay nada que proteger de CSRF
            .cors(AbstractHttpConfigurer::disable)
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            // La página de Swagger necesita cargar sus propios scripts y estilos.
            .headers(h -> h
                .contentSecurityPolicy(csp -> csp.policyDirectives(
                    "default-src 'self'; img-src 'self' data:; style-src 'self' 'unsafe-inline'; frame-ancestors 'none'"))
                .frameOptions(f -> f.deny()));
        return http.build();
    }
}