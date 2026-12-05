package com.proyecto.vehiculos.vehicle.dto;

import com.proyecto.vehiculos.common.validation.HttpUrl;
import com.proyecto.vehiculos.common.validation.ModelYear;
import com.proyecto.vehiculos.vehicle.CurrencyCode;
import com.proyecto.vehiculos.vehicle.FuelType;
import com.proyecto.vehiculos.vehicle.Transmission;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/** Datos que el administrador envía para crear o modificar un vehículo. */
public record VehicleRequest(

        @NotBlank @Size(max = 120)
        String name,

        @NotNull @ModelYear
        Integer year,

        @NotNull @Min(0) @Max(2_000_000)
        Integer mileage,

        @NotNull
        FuelType fuelType,

        @NotNull
        Transmission transmission,

        // 12 dígitos enteros y 2 decimales: coincide con NUMERIC(14,2) de la base
        @NotNull @DecimalMin("0.00") @Digits(integer = 12, fraction = 2)
        BigDecimal price,

        @NotNull
        CurrencyCode currency,

        @NotBlank @HttpUrl
        String publicationUrl) {
}