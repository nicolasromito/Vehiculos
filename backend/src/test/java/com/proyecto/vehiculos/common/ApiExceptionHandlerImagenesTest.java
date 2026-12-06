package com.proyecto.vehiculos.common;

import com.proyecto.vehiculos.image.ImageProcessingException;
import com.proyecto.vehiculos.image.InvalidImageException;
import com.proyecto.vehiculos.storage.StorageException;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class ApiExceptionHandlerImagenesTest {

    private final ApiExceptionHandler manejador = new ApiExceptionHandler();

    @Test
    void unaFotoInvalidaDa400ConSuMensaje() {
        ResponseEntity<Map<String, String>> respuesta =
                manejador.imagenInvalida(new InvalidImageException("La foto es demasiado chica"));

        assertEquals(400, respuesta.getStatusCode().value());
        assertEquals(Map.of("error", "La foto es demasiado chica"), respuesta.getBody());
    }

    @Test
    void unaFallaDelAlmacenamientoDa500GenericoSinDetallesInternos() {
        ResponseEntity<Map<String, String>> respuesta =
                manejador.falloDeImagen(new StorageException("endpoint secreto https://interno.example"));

        assertEquals(500, respuesta.getStatusCode().value());
        assertFalse(respuesta.getBody().toString().contains("secreto"));
        assertFalse(respuesta.getBody().toString().contains("interno"));
    }

    @Test
    void unaFallaDeProcesamientoDa500GenericoSinDetallesInternos() {
        ResponseEntity<Map<String, String>> respuesta =
                manejador.falloDeImagen(new ImageProcessingException("libwebp nativo falló en 0xDEADBEEF"));

        assertEquals(500, respuesta.getStatusCode().value());
        assertFalse(respuesta.getBody().toString().contains("libwebp"));
        assertFalse(respuesta.getBody().toString().contains("0xDEADBEEF"));
    }

    @Test
    void unArchivoQueSuperaElLimiteDa413() {
        ResponseEntity<Map<String, String>> respuesta = manejador.archivoDemasiadoGrande();

        assertEquals(413, respuesta.getStatusCode().value());
        assertEquals(Map.of("error", "La foto supera el tamaño máximo de 10 MB"), respuesta.getBody());
    }
}