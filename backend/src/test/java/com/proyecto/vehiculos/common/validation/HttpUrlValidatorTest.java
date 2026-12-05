package com.proyecto.vehiculos.common.validation;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HttpUrlValidatorTest {

    private final HttpUrlValidator validador = new HttpUrlValidator();

    @ParameterizedTest
    @ValueSource(strings = {
            "https://ejemplo.com/a",
            "http://ejemplo.com",
            "HTTPS://EJEMPLO.COM/Publicacion",
            "https://auto.mercadolibre.com.ar/MLA-123-un-auto_JM#position=1&search_layout=grid"
    })
    void aceptaUrlsHttpYHttpsValidas(String url) {
        assertTrue(validador.isValid(url, null));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "javascript:alert(1)",
            "data:text/html,<script>alert(1)</script>",
            "ftp://ejemplo.com/archivo",
            "file:///etc/passwd",
            "//ejemplo.com/a",
            "ejemplo.com",
            "",
            "https://",
            "https:///sin-host",
            "https://usuario:clave@ejemplo.com",
            "https://usuario@ejemplo.com",
            " https://ejemplo.com",
            "https://ejemplo.com/con espacio"
    })
    void rechazaUrlsPeligrosasOMalformadas(String url) {
        assertFalse(validador.isValid(url, null));
    }

    @Test
    void rechazaUrlsDemasiadoLargas() {
        assertFalse(validador.isValid("https://ejemplo.com/" + "a".repeat(2050), null));
    }

    @Test
    void unValorNuloLoDecideNotBlank() {
        assertTrue(validador.isValid(null, null));
    }
}