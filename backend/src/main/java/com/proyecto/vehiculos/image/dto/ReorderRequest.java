package com.proyecto.vehiculos.image.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Orden deseado de las fotos de un vehículo: ids de todas sus fotos, de la primera a la última.
 * El tope de 40 coincide con el máximo de fotos por vehículo; el servicio valida el resto.
 */
public record ReorderRequest(
        @NotNull(message = "Falta la lista de fotos")
        @Size(max = 40, message = "Hay demasiadas fotos en la lista")
        List<@NotNull(message = "Hay un id de foto vacío") Long> imageIds) {
}