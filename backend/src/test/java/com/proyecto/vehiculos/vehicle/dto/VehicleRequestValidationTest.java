package com.proyecto.vehiculos.vehicle.dto;

import com.proyecto.vehiculos.vehicle.CurrencyCode;
import com.proyecto.vehiculos.vehicle.FuelType;
import com.proyecto.vehiculos.vehicle.Transmission;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VehicleRequestValidationTest {

    private static final Validator validador =
            Validation.buildDefaultValidatorFactory().getValidator();

    private static VehicleRequest crear(String nombre, Integer anio, Integer km, BigDecimal precio, String url) {
        return new VehicleRequest(nombre, anio, km, FuelType.NAFTA, Transmission.MANUAL,
                precio, CurrencyCode.ARS, url);
    }

    private static VehicleRequest valido() {
        return crear("Fiat Cronos 1.3 Drive", 2022, 45000, new BigDecimal("18500000.00"),
                "https://ejemplo.com/a");
    }

    private static Set<String> camposInvalidos(VehicleRequest solicitud) {
        return validador.validate(solicitud).stream()
                .map(v -> v.getPropertyPath().toString())
                .collect(Collectors.toSet());
    }

    @Test
    void unaSolicitudCorrectaNoTieneErrores() {
        assertTrue(camposInvalidos(valido()).isEmpty());
    }

    @Test
    void rechazaNombreVacio() {
        assertEquals(Set.of("name"), camposInvalidos(
                crear("   ", 2022, 45000, new BigDecimal("1000"), "https://ejemplo.com/a")));
    }

    @Test
    void rechazaNombreMuyLargo() {
        assertEquals(Set.of("name"), camposInvalidos(
                crear("a".repeat(121), 2022, 45000, new BigDecimal("1000"), "https://ejemplo.com/a")));
    }

    @Test
    void rechazaAnioFueraDeRango() {
        assertEquals(Set.of("year"), camposInvalidos(
                crear("Auto", 1800, 45000, new BigDecimal("1000"), "https://ejemplo.com/a")));
    }

    @Test
    void rechazaAnioNulo() {
        assertEquals(Set.of("year"), camposInvalidos(
                crear("Auto", null, 45000, new BigDecimal("1000"), "https://ejemplo.com/a")));
    }

    @Test
    void rechazaKilometrajeNegativo() {
        assertEquals(Set.of("mileage"), camposInvalidos(
                crear("Auto", 2022, -1, new BigDecimal("1000"), "https://ejemplo.com/a")));
    }

    @Test
    void rechazaKilometrajeExcesivo() {
        assertEquals(Set.of("mileage"), camposInvalidos(
                crear("Auto", 2022, 2_000_001, new BigDecimal("1000"), "https://ejemplo.com/a")));
    }

    @Test
    void rechazaPrecioNegativo() {
        assertEquals(Set.of("price"), camposInvalidos(
                crear("Auto", 2022, 45000, new BigDecimal("-1"), "https://ejemplo.com/a")));
    }

    @Test
    void rechazaPrecioConMasDeDosDecimales() {
        assertEquals(Set.of("price"), camposInvalidos(
                crear("Auto", 2022, 45000, new BigDecimal("10.123"), "https://ejemplo.com/a")));
    }

    @Test
    void rechazaPrecioConDemasiadosDigitosEnteros() {
        assertEquals(Set.of("price"), camposInvalidos(
                crear("Auto", 2022, 45000, new BigDecimal("1234567890123.00"), "https://ejemplo.com/a")));
    }

    @Test
    void rechazaUrlConProtocoloPeligroso() {
        assertEquals(Set.of("publicationUrl"), camposInvalidos(
                crear("Auto", 2022, 45000, new BigDecimal("1000"), "javascript:alert(1)")));
    }

    @Test
    void rechazaUrlVacia() {
        assertTrue(camposInvalidos(
                crear("Auto", 2022, 45000, new BigDecimal("1000"), "")).contains("publicationUrl"));
    }

    @Test
    void rechazaCamposObligatoriosNulos() {
        VehicleRequest sinDatos = new VehicleRequest(null, null, null, null, null, null, null, null);

        assertEquals(
                Set.of("name", "year", "mileage", "fuelType", "transmission", "price", "currency", "publicationUrl"),
                camposInvalidos(sinDatos));
    }
}