package com.proyecto.vehiculos.image;

/**
 * Falla interna al procesar una imagen (no es culpa del usuario).
 * Se distingue de InvalidImageException, que sí indica una foto inaceptable.
 */
public class ImageProcessingException extends RuntimeException {

    public ImageProcessingException(String message) {
        super(message);
    }

    public ImageProcessingException(String message, Throwable cause) {
        super(message, cause);
    }
}