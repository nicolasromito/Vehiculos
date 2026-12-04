package com.proyecto.vehiculos.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class PasswordConfig {

    @Bean
    PasswordEncoder passwordEncoder() {
        // Argon2id: sal de 16 bytes, hash de 32 bytes, 1 hilo,
        // 19 MiB de memoria y 2 iteraciones (valores recomendados por OWASP).
        return new Argon2PasswordEncoder(16, 32, 1, 19456, 2);
    }
}