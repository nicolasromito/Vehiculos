package com.proyecto.vehiculos.vehicle.dto;

import com.proyecto.vehiculos.image.dto.ImageResponse;
import com.proyecto.vehiculos.image.dto.ImageVariantsResponse;
import com.proyecto.vehiculos.image.dto.PublicImageResponse;
import com.proyecto.vehiculos.vehicle.CurrencyCode;
import com.proyecto.vehiculos.vehicle.FuelType;
import com.proyecto.vehiculos.vehicle.Transmission;
import com.proyecto.vehiculos.vehicle.Vehicle;
import org.junit.jupiter.api.Test;

import java.lang.reflect.RecordComponent;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

class VehicleResponseTest {

    private static final ImageVariantsResponse URLS = new ImageVariantsResponse(
            "https://cdn.test/a/large.webp", "https://cdn.test/a/medium.webp", "https://cdn.test/a/thumb.webp");

    private static Vehicle vehiculo() {
        return new Vehicle("Fiat Cronos", 2022, 45000, FuelType.NAFTA, Transmission.MANUAL,
                new BigDecimal("18500000.00"), CurrencyCode.ARS, "https://ejemplo.com/a");
    }

    private static Set<String> campos(Class<? extends Record> tipo) {
        return Arrays.stream(tipo.getRecordComponents())
                .map(RecordComponent::getName)
                .collect(Collectors.toSet());
    }

    // ---------------------------------------------------------- respuesta pública

    @Test
    void laRespuestaPublicaCopiaLosDatosDelVehiculo() {
        PublicVehicleResponse r = PublicVehicleResponse.from(vehiculo(), null);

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
    void laRespuestaPublicaLlevaLaPortadaOEsNulaSiNoHayFotos() {
        PublicImageResponse portada = new PublicImageResponse(3000, 2000, URLS);

        assertSame(portada, PublicVehicleResponse.from(vehiculo(), portada).cover());
        assertNull(PublicVehicleResponse.from(vehiculo(), null).cover());
    }

    @Test
    void laRespuestaPublicaNoExponeDatosInternos() {
        Set<String> campos = campos(PublicVehicleResponse.class);

        assertFalse(campos.contains("available"));
        assertFalse(campos.contains("createdAt"));
        assertFalse(campos.contains("updatedAt"));
    }

    // ------------------------------------------------------- ficha pública

    @Test
    void laFichaPublicaCopiaLosDatosYLasFotosEnElMismoOrden() {
        PublicImageResponse primera = new PublicImageResponse(3000, 2000, URLS);
        PublicImageResponse segunda = new PublicImageResponse(1200, 800, URLS);

        PublicVehicleDetailResponse r = PublicVehicleDetailResponse.from(vehiculo(), List.of(primera, segunda));

        assertEquals("Fiat Cronos", r.name());
        assertEquals("https://ejemplo.com/a", r.publicationUrl());
        assertEquals(List.of(primera, segunda), r.images());
    }

    @Test
    void laFichaPublicaNoExponeDatosInternos() {
        Set<String> campos = campos(PublicVehicleDetailResponse.class);

        assertFalse(campos.contains("available"));
        assertFalse(campos.contains("createdAt"));
        assertFalse(campos.contains("updatedAt"));
    }

    @Test
    void laFotoPublicaNoExponeIdOrdenPrincipalNiClaveInterna() {
        Set<String> campos = campos(PublicImageResponse.class);

        assertEquals(Set.of("width", "height", "urls"), campos);
    }

    // --------------------------------------------------------- respuesta admin

    @Test
    void laRespuestaDeAdminIncluyeElEstado() {
        Vehicle v = vehiculo();
        v.setAvailable(false);

        AdminVehicleResponse r = AdminVehicleResponse.from(v, List.of());

        assertEquals("Fiat Cronos", r.name());
        assertFalse(r.available());
    }

    @Test
    void laRespuestaDeAdminLlevaTodasLasFotos() {
        ImageResponse foto = new ImageResponse(11L, 1, true, 3000, 2000, URLS);

        AdminVehicleResponse r = AdminVehicleResponse.from(vehiculo(), List.of(foto));

        assertEquals(List.of(foto), r.images());
    }
}