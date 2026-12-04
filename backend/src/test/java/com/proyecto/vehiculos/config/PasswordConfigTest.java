package com.proyecto.vehiculos.config;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PasswordConfigTest {

    private final PasswordEncoder encoder = new PasswordConfig().passwordEncoder();

    @Test
    void generaHashArgon2idQueNoContieneLaContrasena() {
        String hash = encoder.encode("ContrasenaDePrueba123");

        assertTrue(hash.startsWith("$argon2id$"));
        assertFalse(hash.contains("ContrasenaDePrueba123"));
    }

    @Test
    void aceptaLaContrasenaCorrectaYRechazaLaIncorrecta() {
        String hash = encoder.encode("ContrasenaDePrueba123");

        assertTrue(encoder.matches("ContrasenaDePrueba123", hash));
        assertFalse(encoder.matches("otraContrasena", hash));
    }

    @Test
    void dosHashesDeLaMismaContrasenaSonDistintos() {
        assertNotEquals(encoder.encode("abc"), encoder.encode("abc"));
    }
}