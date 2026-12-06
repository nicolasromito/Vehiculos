package com.proyecto.vehiculos.image;

/** Resultado de validar una foto: su formato real y sus dimensiones en píxeles. */
public record ValidatedImage(ImageFormat format, int width, int height) {
}