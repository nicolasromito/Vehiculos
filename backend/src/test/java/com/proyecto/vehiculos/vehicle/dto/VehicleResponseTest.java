package com.proyecto.vehiculos.vehicle.dto;

import com.proyecto.vehiculos.vehicle.CurrencyCode;
import com.proyecto.vehiculos.vehicle.FuelType;
import com.proyecto.vehiculos.vehicle.Transmission;
import com.proyecto.vehiculos.vehicle.Vehicle;
import org.junit.jupiter.api.Test;

import java.lang.reflect.RecordComponent;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class VehicleResponseTest {

    private static Vehicle vehiculo() {
        return new Vehicle("Fiat Cronos", 2022, 45000, FuelType.NAFTA, Transmission.MANUAL,
                new BigDecimal("18500000.00"), CurrencyCode.ARS, "https://ejemplo.com/a");
    }

    @Test
    void laRespuestaPublicaCopiaLosDatosDelVehiculo() {
        PublicVehicleResponse r = PublicVehicleResponse.from(vehiculo());

        assertEquals("Fiat Cronos", r.name());
        assertEquals(2022, r.year());
        assertEquals(45000, r.mileage());
        assertEquals(FuelType.NAFTA, r.fuelType());
        assertEquals(Transmission.MANUAL, r.transmission());
        assertEquals(new BigDecimal("18500000.00"), r.price());
        assertEquals(CurrencyCode.ARS, r.currency());
        assertEquals("https://ejemplo.com/a", r.publicationUrl());
    }

    @Test
    void laRespuestaPublicaNoExponeDatosInternos() {
        Set<String> campos = Arrays.stream(PublicVehicleResponse.class.getRecordComponents())
                .map(RecordComponent::getName)
                .collect(Collectors.toSet());

        assertFalse(campos.contains("available"));
        assertFalse(campos.contains("createdAt"));
        assertFalse(campos.contains("updatedAt"));
    }

        @Test
    void laRespuestaDeAdminIncluyeElEstado() {
        Vehicle v = vehiculo();
        v.setAvailable(false);

        AdminVehicleResponse r = AdminVehicleResponse.from(v);

        assertEquals("Fiat Cronos", r.name());
        assertFalse(r.available());
    }
}