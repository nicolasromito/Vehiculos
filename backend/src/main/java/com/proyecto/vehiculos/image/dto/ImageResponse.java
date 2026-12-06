package com.proyecto.vehiculos.image.dto;

import com.proyecto.vehiculos.image.VehicleImage;

/** Foto de un vehículo tal como la ve el panel de administración. */
public record ImageResponse(
        Long id,
        int displayOrder,
        boolean primary,
        int width,
        int height,
        ImageVariantsResponse urls) {

    public static ImageResponse from(VehicleImage imagen, ImageVariantsResponse urls) {
        return new ImageResponse(
                imagen.getId(),
                imagen.getDisplayOrder(),
                imagen.isPrimary(),
                imagen.getWidth(),
                imagen.getHeight(),
                urls);
    }
}