package com.proyecto.vehiculos.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    /**
     * Postura inicial: todo denegado, salvo el estado de salud (sin detalles).
     * Los endpoints públicos y administrativos se habilitarán explícitamente
     * en módulos posteriores.
     */
    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .csrf(Customizer.withDefaults())
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/api/actuator/health", "/api/actuator/health/**").permitAll()
                .anyRequest().denyAll()
            );
        return http.build();
    }

    /**
     * Evita que Spring Boot cree el usuario por defecto con contraseña aleatoria.
     * No existe ningún usuario hasta que se implemente la autenticación (módulo 3).
     */
    @Bean
    UserDetailsService sinUsuarios() {
        return username -> {
            throw new UsernameNotFoundException("Usuario no encontrado");
        };
    }
}