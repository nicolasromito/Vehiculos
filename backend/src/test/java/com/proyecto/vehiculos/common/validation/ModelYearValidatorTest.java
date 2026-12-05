package com.proyecto.vehiculos.common.validation;

import org.junit.jupiter.api.Test;

import java.time.Year;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModelYearValidatorTest {

    private final ModelYearValidator validador = new ModelYearValidator();
    private final int actual = Year.now().getValue();

    @Test
    void aceptaElLimiteInferior() {
        assertTrue(validador.isValid(1900, null));
    }

    @Test
    void rechazaAnterioresA1900() {
        assertFalse(validador.isValid(1899, null));
    }

    @Test
    void aceptaElAnioActualYElProximo() {
        assertTrue(validador.isValid(actual, null));
        assertTrue(validador.isValid(actual + 1, null));
    }

    @Test
    void rechazaDosAniosAdelanteOMas() {
        assertFalse(validador.isValid(actual + 2, null));
    }

    @Test
    void unValorNuloLoDecideNotNull() {
        assertTrue(validador.isValid(null, null));
    }
}