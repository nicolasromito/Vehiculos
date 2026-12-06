package com.proyecto.vehiculos.common;

import com.proyecto.vehiculos.image.ImageProcessingException;
import com.proyecto.vehiculos.image.InvalidImageException;
import com.proyecto.vehiculos.storage.StorageException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Manejo central de errores. Regla: al cliente nunca se le muestran detalles internos
 * (tablas, restricciones, clases ni mensajes de Java); eso queda solo en el log del servidor.
 */
@RestControllerAdvice
public class ApiExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<Map<String, Object>> datosInvalidos(MethodArgumentNotValidException ex) {
        Map<String, String> campos = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors()
                .forEach(error -> campos.putIfAbsent(error.getField(), error.getDefaultMessage()));
        return ResponseEntity.badRequest().body(Map.of(
                "error", "Hay datos inválidos",
                "fields", campos));
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    ResponseEntity<Map<String, String>> solicitudInvalida() {
        return ResponseEntity.badRequest().body(Map.of("error", "Solicitud inválida"));
    }

    @ExceptionHandler(NotFoundException.class)
    ResponseEntity<Map<String, String>> noEncontrado(NotFoundException ex) {
        log.debug("Recurso no encontrado: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "Recurso no encontrado"));
    }

    // ------------------------------------------------------------- NUEVO: fotos

    /** NUEVO. El mensaje de InvalidImageException está pensado para el usuario: se muestra tal cual. */
    @ExceptionHandler(InvalidImageException.class)
    ResponseEntity<Map<String, String>> imagenInvalida(InvalidImageException ex) {
        log.debug("Foto rechazada: {}", ex.getMessage());
        return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
    }

    /** NUEVO. Fallos internos al procesar o guardar: el detalle va al log, al cliente un mensaje genérico. */
    @ExceptionHandler({StorageException.class, ImageProcessingException.class})
    ResponseEntity<Map<String, String>> falloDeImagen(RuntimeException ex) {
        log.error("Fallo al procesar o guardar una foto", ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Map.of("error", "No se pudo guardar la foto. Probá de nuevo en unos minutos"));
    }

    /** NUEVO. El archivo supera el límite multipart de Spring (413). */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    ResponseEntity<Map<String, String>> archivoDemasiadoGrande() {
        return ResponseEntity.status(413)
                .body(Map.of("error", "La foto supera el tamaño máximo de 10 MB"));
    }

    // --------------------------------------------------------------------------

    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<Map<String, String>> conflicto(DataIntegrityViolationException ex) {
        // El detalle (nombre de la restricción, tabla) queda en el log, nunca en la respuesta.
        log.warn("Violación de integridad de datos", ex);
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(Map.of("error", "La operación entra en conflicto con los datos existentes"));
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<Map<String, String>> inesperado(Exception ex) throws Exception {
        // Los errores de permisos los resuelve Spring Security (401/403): no se pisan acá.
        if (ex instanceof AccessDeniedException || ex instanceof AuthenticationException) {
            throw ex;
        }
        // Errores propios de Spring MVC (405, 415, etc.): se conserva su código, con mensaje genérico.
        if (ex instanceof ErrorResponse respuesta) {
            return ResponseEntity.status(respuesta.getStatusCode())
                    .headers(respuesta.getHeaders())
                    .body(Map.of("error", mensajeGenerico(respuesta.getStatusCode().value())));
        }
        log.error("Error inesperado", ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Map.of("error", "Error interno del servidor"));
    }

    private static String mensajeGenerico(int codigo) {
        return switch (codigo) {
            case 400 -> "Solicitud inválida";
            case 404 -> "Recurso no encontrado";
            case 405 -> "Método no permitido";
            case 406 -> "Formato de respuesta no soportado";
            case 413 -> "El archivo es demasiado grande";
            case 415 -> "Tipo de contenido no soportado";
            default -> "No se pudo procesar la solicitud";
        };
    }
}