package com.proyecto.vehiculos.vehicle.dto;

import com.proyecto.vehiculos.image.dto.PublicImageResponse;
import com.proyecto.vehiculos.vehicle.CurrencyCode;
import com.proyecto.vehiculos.vehicle.FuelType;
import com.proyecto.vehiculos.vehicle.Transmission;
import com.proyecto.vehiculos.vehicle.Vehicle;

import java.math.BigDecimal;

/** Lo que ven los visitantes en el catálogo: datos del vehículo y su foto principal (si tiene). */
public record PublicVehicleResponse(
        Long id,
        String name,
        int year,
        int mileage,
        FuelType fuelType,
        Transmission transmission,
        BigDecimal price,
        CurrencyCode currency,
        String publicationUrl,
        PublicImageResponse cover) {

    public static PublicVehicleResponse from(Vehicle vehicle, PublicImageResponse cover) {
        return new PublicVehicleResponse(
                vehicle.getId(),
                vehicle.getName(),
                vehicle.getYear(),
                vehicle.getMileage(),
                vehicle.getFuelType(),
                vehicle.getTransmission(),
                vehicle.getPrice(),
                vehicle.getCurrency(),
                vehicle.getPublicationUrl(),
                cover);
    }
}