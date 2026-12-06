package com.proyecto.vehiculos.image.dto;

/**
 * Foto tal como la ven los visitantes. No lleva id, ni marca de principal, ni clave interna:
 * solo las medidas de la original (para reservar el espacio en pantalla) y las URLs.
 */
public record PublicImageResponse(int width, int height, ImageVariantsResponse urls) {
}