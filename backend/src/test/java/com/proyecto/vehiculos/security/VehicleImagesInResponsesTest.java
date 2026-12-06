package com.proyecto.vehiculos.security;

import com.proyecto.vehiculos.common.NotFoundException;
import com.proyecto.vehiculos.image.VehicleImage;
import com.proyecto.vehiculos.user.Role;
import com.proyecto.vehiculos.vehicle.CurrencyCode;
import com.proyecto.vehiculos.vehicle.FuelType;
import com.proyecto.vehiculos.vehicle.Transmission;
import com.proyecto.vehiculos.vehicle.Vehicle;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Qué fotos ve cada audiencia, y que lo público nunca expone datos internos. */
class VehicleImagesInResponsesTest extends SecurityTestSupport {

    private static Vehicle vehiculo(long id) {
        Vehicle v = new Vehicle("Fiat Cronos", 2022, 45000, FuelType.NAFTA, Transmission.MANUAL,
                new BigDecimal("18500000.00"), CurrencyCode.ARS, "https://ejemplo.com/a");
        ReflectionTestUtils.setField(v, "id", id);
        return v;
    }

    private static VehicleImage foto(long id, int orden, boolean principal) {
        VehicleImage f = new VehicleImage("vehicles/5/k" + id, orden, principal, 3000, 2000);
        ReflectionTestUtils.setField(f, "id", id);
        return f;
    }

    // ------------------------------------------------------- catálogo público

    @Test
    void elCatalogoPublicoTraeLaPortadaConLasUrlsDeLasTresVariantes() throws Exception {
        when(vehicleService.listarPublicos(0, 12))
                .thenReturn(new PageImpl<>(List.of(vehiculo(5)), PageRequest.of(0, 12), 1));
        when(vehicleImageService.portadas(anyCollection())).thenReturn(Map.of(5L, foto(11, 1, true)));

        mvc.perform(get("/api/public/vehicles"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].cover.width").value(3000))
                .andExpect(jsonPath("$.content[0].cover.height").value(2000))
                .andExpect(jsonPath("$.content[0].cover.urls.large").value("https://cdn.test/vehicles/5/k11/large.webp"))
                .andExpect(jsonPath("$.content[0].cover.urls.medium").value("https://cdn.test/vehicles/5/k11/medium.webp"))
                .andExpect(jsonPath("$.content[0].cover.urls.thumb").value("https://cdn.test/vehicles/5/k11/thumb.webp"))
                .andExpect(jsonPath("$.content[0].cover.id").doesNotExist())
                .andExpect(jsonPath("$.content[0].cover.primary").doesNotExist())
                .andExpect(jsonPath("$.content[0].cover.storageKey").doesNotExist());
    }

    @Test
    void unVehiculoSinFotosSeListaSinPortada() throws Exception {
        when(vehicleService.listarPublicos(0, 12))
                .thenReturn(new PageImpl<>(List.of(vehiculo(5)), PageRequest.of(0, 12), 1));
        when(vehicleImageService.portadas(anyCollection())).thenReturn(Map.of());

        mvc.perform(get("/api/public/vehicles"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].name").value("Fiat Cronos"))
                .andExpect(jsonPath("$.content[0].cover").doesNotExist());
    }

    // ---------------------------------------------------------- ficha pública

    @Test
    void laFichaPublicaTraeTodasLasFotosEnOrdenSinDatosInternos() throws Exception {
        when(vehicleService.obtenerPublico(5L)).thenReturn(vehiculo(5));
        when(vehicleImageService.listar(5L)).thenReturn(List.of(foto(12, 1, false), foto(11, 2, true)));

        mvc.perform(get("/api/public/vehicles/5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.images", hasSize(2)))
                .andExpect(jsonPath("$.images[0].urls.large").value("https://cdn.test/vehicles/5/k12/large.webp"))
                .andExpect(jsonPath("$.images[1].urls.large").value("https://cdn.test/vehicles/5/k11/large.webp"))
                .andExpect(jsonPath("$.images[0].id").doesNotExist())
                .andExpect(jsonPath("$.images[0].primary").doesNotExist())
                .andExpect(jsonPath("$.images[0].storageKey").doesNotExist());
    }

    @Test
    void laFichaDeUnVehiculoNoDisponibleDa404SinConsultarFotos() throws Exception {
        when(vehicleService.obtenerPublico(7L)).thenThrow(new NotFoundException("Vehículo público 7"));

        mvc.perform(get("/api/public/vehicles/7"))
                .andExpect(status().isNotFound());

        verifyNoInteractions(vehicleImageService);
    }

    // ------------------------------------------------------------------ admin

    @Test
    void elDetalleAdminTraeTodasLasFotosConIdOrdenYPrincipal() throws Exception {
        when(vehicleService.obtener(5L)).thenReturn(vehiculo(5));
        when(vehicleImageService.listar(5L)).thenReturn(List.of(foto(11, 1, true), foto(12, 2, false)));

        mvc.perform(get("/api/admin/vehicles/5").session(sesion(Role.ADMIN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.images", hasSize(2)))
                .andExpect(jsonPath("$.images[0].id").value(11))
                .andExpect(jsonPath("$.images[0].primary").value(true))
                .andExpect(jsonPath("$.images[1].id").value(12))
                .andExpect(jsonPath("$.images[1].displayOrder").value(2))
                .andExpect(jsonPath("$.images[1].urls.thumb").value("https://cdn.test/vehicles/5/k12/thumb.webp"))
                .andExpect(jsonPath("$.images[0].storageKey").doesNotExist());
    }

    @Test
    void elListadoAdminTraeLasFotosDeCadaVehiculo() throws Exception {
        when(vehicleService.listarTodos(0, 12))
                .thenReturn(new PageImpl<>(List.of(vehiculo(5)), PageRequest.of(0, 12), 1));
        when(vehicleImageService.listarPorVehiculo(anyCollection()))
                .thenReturn(Map.of(5L, List.of(foto(11, 1, true), foto(12, 2, false))));

        mvc.perform(get("/api/admin/vehicles").session(sesion(Role.ADMIN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].images", hasSize(2)))
                .andExpect(jsonPath("$.content[0].images[1].id").value(12));
    }

    @Test
    void alEditarUnVehiculoLaRespuestaIncluyeSusFotos() throws Exception {
        when(vehicleService.actualizar(eq(5L), any())).thenReturn(vehiculo(5));
        when(vehicleImageService.listar(5L)).thenReturn(List.of(foto(11, 1, true)));

        String cuerpo = """
                {"name":"Fiat Cronos","year":2022,"mileage":45000,"fuelType":"NAFTA","transmission":"MANUAL",
                 "price":18500000.00,"currency":"ARS","publicationUrl":"https://ejemplo.com/a"}""";

        mvc.perform(put("/api/admin/vehicles/5").contentType(MediaType.APPLICATION_JSON).content(cuerpo)
                        .session(sesion(Role.ADMIN)).with(conCsrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.images", hasSize(1)))
                .andExpect(jsonPath("$.images[0].id").value(11));
    }
}