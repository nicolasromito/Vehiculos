package com.proyecto.vehiculos.vehicle.dto;

import com.proyecto.vehiculos.vehicle.CurrencyCode;
import com.proyecto.vehiculos.vehicle.FuelType;
import com.proyecto.vehiculos.vehicle.Transmission;
import com.proyecto.vehiculos.vehicle.Vehicle;

import java.math.BigDecimal;
import java.time.Instant;

/** Lo que ve el administrador: incluye estado y fechas. */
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
        Instant updatedAt) {

    public static AdminVehicleResponse from(Vehicle vehicle) {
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
                vehicle.getUpdatedAt());
    }
}