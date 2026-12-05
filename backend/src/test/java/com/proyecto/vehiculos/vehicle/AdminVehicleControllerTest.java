package com.proyecto.vehiculos.vehicle;

import com.proyecto.vehiculos.common.ApiExceptionHandler;
import com.proyecto.vehiculos.common.NotFoundException;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AdminVehicleControllerTest {

    private static final String JSON_VALIDO = """
            {"name":"Fiat Cronos","year":2022,"mileage":45000,"fuelType":"NAFTA",
             "transmission":"MANUAL","price":18500000.00,"currency":"ARS",
             "publicationUrl":"https://ejemplo.com/a"}
            """;

    private final VehicleService servicio = mock(VehicleService.class);
    private final MockMvc mvc = MockMvcBuilders
            .standaloneSetup(new AdminVehicleController(servicio))
            .setControllerAdvice(new ApiExceptionHandler())
            .build();

    private static Vehicle vehiculo(boolean disponible) {
        Vehicle v = new Vehicle("Fiat Cronos", 2022, 45000, FuelType.NAFTA, Transmission.MANUAL,
                new BigDecimal("18500000.00"), CurrencyCode.ARS, "https://ejemplo.com/a");
        v.setAvailable(disponible);
        ReflectionTestUtils.setField(v, "id", 5L);
        return v;
    }

    // ---------------------------------------------------------------- crear

    @Test
    void crearDevuelve201ConLocationYElVehiculoNoDisponible() throws Exception {
        when(servicio.crear(any())).thenReturn(vehiculo(false));

        mvc.perform(post("/api/admin/vehicles").contentType(MediaType.APPLICATION_JSON).content(JSON_VALIDO))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/admin/vehicles/5"))
                .andExpect(jsonPath("$.id").value(5))
                .andExpect(jsonPath("$.available").value(false));
    }

    @Test
    void crearConDatosInvalidosDevuelve400YNoLlamaAlServicio() throws Exception {
        String conPrecioNegativo = JSON_VALIDO.replace("18500000.00", "-1");

        mvc.perform(post("/api/admin/vehicles").contentType(MediaType.APPLICATION_JSON).content(conPrecioNegativo))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.price").exists());

        verify(servicio, never()).crear(any());
    }

    @Test
    void crearConUrlPeligrosaDevuelve400() throws Exception {
        String conUrlPeligrosa = JSON_VALIDO.replace("https://ejemplo.com/a", "javascript:alert(1)");

        mvc.perform(post("/api/admin/vehicles").contentType(MediaType.APPLICATION_JSON).content(conUrlPeligrosa))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.publicationUrl").exists());

        verify(servicio, never()).crear(any());
    }

    @Test
    void crearIgnoraLosCamposQueElClienteNoDeberiaEnviar() throws Exception {
        when(servicio.crear(any())).thenReturn(vehiculo(false));
        String conCamposExtra = JSON_VALIDO.replace("{", "{\"id\":999,\"available\":true,\"createdAt\":\"2000-01-01T00:00:00Z\",");

        mvc.perform(post("/api/admin/vehicles").contentType(MediaType.APPLICATION_JSON).content(conCamposExtra))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(5))
                .andExpect(jsonPath("$.available").value(false));
    }

    // ----------------------------------------------------------- actualizar

    @Test
    void actualizarDevuelve200() throws Exception {
        when(servicio.actualizar(eq(5L), any())).thenReturn(vehiculo(true));

        mvc.perform(put("/api/admin/vehicles/5").contentType(MediaType.APPLICATION_JSON).content(JSON_VALIDO))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Fiat Cronos"));
    }

    @Test
    void actualizarUnVehiculoInexistenteDevuelve404() throws Exception {
        when(servicio.actualizar(eq(9L), any())).thenThrow(new NotFoundException("Vehículo 9"));

        mvc.perform(put("/api/admin/vehicles/9").contentType(MediaType.APPLICATION_JSON).content(JSON_VALIDO))
                .andExpect(status().isNotFound());
    }

    // --------------------------------------------------------- disponibilidad

    @Test
    void cambiarDisponibilidadDevuelveElEstadoNuevo() throws Exception {
        when(servicio.cambiarDisponibilidad(5L, true)).thenReturn(vehiculo(true));

        mvc.perform(patch("/api/admin/vehicles/5/availability")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"available\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(true));
    }

    @Test
    void cambiarDisponibilidadSinElValorDevuelve400() throws Exception {
        mvc.perform(patch("/api/admin/vehicles/5/availability")
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());

        verify(servicio, never()).cambiarDisponibilidad(any(), org.mockito.ArgumentMatchers.anyBoolean());
    }

    // -------------------------------------------------------------- eliminar

    @Test
    void eliminarDevuelve204() throws Exception {
        mvc.perform(delete("/api/admin/vehicles/5"))
                .andExpect(status().isNoContent());

        verify(servicio).eliminar(5L);
    }

    @Test
    void eliminarUnVehiculoInexistenteDevuelve404() throws Exception {
        doThrow(new NotFoundException("Vehículo 9")).when(servicio).eliminar(9L);

        mvc.perform(delete("/api/admin/vehicles/9"))
                .andExpect(status().isNotFound());
    }

    // --------------------------------------------------------------- listado

    @Test
    void listarIncluyeElEstadoYLasFechasParaElAdministrador() throws Exception {
        when(servicio.listarTodos(0, 12))
                .thenReturn(new PageImpl<>(List.of(vehiculo(false)), PageRequest.of(0, 12), 1));

        mvc.perform(get("/api/admin/vehicles"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].available").value(false))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    // -------------------------------------------------------------- seguridad

    @Test
    void elControladorExigeElRolAdmin() {
        PreAuthorize anotacion = AdminVehicleController.class.getAnnotation(PreAuthorize.class);

        assertNotNull(anotacion);
        assertEquals("hasRole('ADMIN')", anotacion.value());
    }
}