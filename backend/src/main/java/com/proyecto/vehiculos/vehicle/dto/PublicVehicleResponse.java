package com.proyecto.vehiculos.vehicle.dto;

import com.proyecto.vehiculos.vehicle.CurrencyCode;
import com.proyecto.vehiculos.vehicle.FuelType;
import com.proyecto.vehiculos.vehicle.Transmission;
import com.proyecto.vehiculos.vehicle.Vehicle;

import java.math.BigDecimal;

/** Lo que ven los visitantes. Solo datos pensados para el público. */
public record PublicVehicleResponse(
        Long id,
        String name,
        int year,
        int mileage,
        FuelType fuelType,
        Transmission transmission,
        BigDecimal price,
        CurrencyCode currency,
        String publicationUrl) {

    public static PublicVehicleResponse from(Vehicle vehicle) {
        return new PublicVehicleResponse(
                vehicle.getId(),
                vehicle.getName(),
                vehicle.getYear(),
                vehicle.getMileage(),
                vehicle.getFuelType(),
                vehicle.getTransmission(),
                vehicle.getPrice(),
                vehicle.getCurrency(),
                vehicle.getPublicationUrl());
    }
}