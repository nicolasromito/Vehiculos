package com.proyecto.vehiculos.image;

/**
 * La foto subida no es aceptable (formato, tamaño, dimensiones o archivo dañado).
 * El mensaje está pensado para mostrarse al usuario: no incluye detalles internos.
 */
public class InvalidImageException extends RuntimeException {

    public InvalidImageException(String message) {
        super(message);
    }

    public InvalidImageException(String message, Throwable cause) {
        super(message, cause);
    }
}