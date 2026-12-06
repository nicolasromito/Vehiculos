package com.proyecto.vehiculos.image;

/** Una variante ya codificada en WebP, con sus dimensiones reales. */
public record ProcessedVariant(ImageVariant variant, byte[] data, int width, int height) {
}