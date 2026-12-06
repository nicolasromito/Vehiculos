package com.proyecto.vehiculos.vehicle.dto;

import com.proyecto.vehiculos.image.dto.PublicImageResponse;
import com.proyecto.vehiculos.vehicle.CurrencyCode;
import com.proyecto.vehiculos.vehicle.FuelType;
import com.proyecto.vehiculos.vehicle.Transmission;
import com.proyecto.vehiculos.vehicle.Vehicle;

import java.math.BigDecimal;
import java.util.List;

/** Lo que ven los visitantes en la ficha: datos del vehículo y todas sus fotos, en orden de galería. */
public record PublicVehicleDetailResponse(
        Long id,
        String name,
        int year,
        int mileage,
        FuelType fuelType,
        Transmission transmission,
        BigDecimal price,
        CurrencyCode currency,
        String publicationUrl,
        List<PublicImageResponse> images) {

    public static PublicVehicleDetailResponse from(Vehicle vehicle, List<PublicImageResponse> images) {
        return new PublicVehicleDetailResponse(
                vehicle.getId(),
                vehicle.getName(),
                vehicle.getYear(),
                vehicle.getMileage(),
                vehicle.getFuelType(),
                vehicle.getTransmission(),
                vehicle.getPrice(),
                vehicle.getCurrency(),
                vehicle.getPublicationUrl(),
                images);
    }
}