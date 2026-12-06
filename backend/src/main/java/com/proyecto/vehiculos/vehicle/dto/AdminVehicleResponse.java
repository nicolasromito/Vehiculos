package com.proyecto.vehiculos.vehicle.dto;

import com.proyecto.vehiculos.image.dto.ImageResponse;
import com.proyecto.vehiculos.vehicle.CurrencyCode;
import com.proyecto.vehiculos.vehicle.FuelType;
import com.proyecto.vehiculos.vehicle.Transmission;
import com.proyecto.vehiculos.vehicle.Vehicle;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** Lo que ve el administrador: incluye estado, fechas y todas las fotos (con su id y orden). */
public record AdminVehicleResponse(
        Long id,
        String name,
        int year,
        int mileage,
        FuelType fuelType,
        Transmission transmission,
        BigDecimal price,
        CurrencyCode currency,
        String publicationUrl,
        boolean available,
        Instant createdAt,
        Instant updatedAt,
        List<ImageResponse> images) {

    public static AdminVehicleResponse from(Vehicle vehicle, List<ImageResponse> images) {
        return new AdminVehicleResponse(
                vehicle.getId(),
                vehicle.getName(),
                vehicle.getYear(),
                vehicle.getMileage(),
                vehicle.getFuelType(),
                vehicle.getTransmission(),
                vehicle.getPrice(),
                vehicle.getCurrency(),
                vehicle.getPublicationUrl(),
                vehicle.isAvailable(),
                vehicle.getCreatedAt(),
                vehicle.getUpdatedAt(),
                images);
    }
}