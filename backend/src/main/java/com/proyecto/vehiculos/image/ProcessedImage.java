package com.proyecto.vehiculos.image;

import java.util.List;

/**
 * Resultado de procesar una foto: dimensiones de la original ya orientada
 * (las que se guardan en la base) y las variantes generadas.
 */
public record ProcessedImage(int width, int height, List<ProcessedVariant> variants) {
}