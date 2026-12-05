package com.proyecto.vehiculos.security;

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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Quién puede (y quién no) usar los endpoints de administración. */
class AdminAccessSecurityTest extends SecurityTestSupport {

    private static final String JSON_VEHICULO = """
            {"name":"Fiat Cronos","year":2022,"mileage":45000,"fuelType":"NAFTA",
             "transmission":"MANUAL","price":18500000.00,"currency":"ARS",
             "publicationUrl":"https://ejemplo.com/a"}
            """;

    private static final String JSON_DISPONIBLE = "{\"available\":true}";

    private static Vehicle vehiculo() {
        Vehicle v = new Vehicle("Fiat Cronos", 2022, 45000, FuelType.NAFTA, Transmission.MANUAL,
                new BigDecimal("18500000.00"), CurrencyCode.ARS, "https://ejemplo.com/a");
        ReflectionTestUtils.setField(v, "id", 5L);
        return v;
    }

    /** Las cuatro operaciones de escritura. Cada llamada arma peticiones nuevas. */
    private static List<MockHttpServletRequestBuilder> escrituras() {
        return List.of(
                post("/api/admin/vehicles").contentType(MediaType.APPLICATION_JSON).content(JSON_VEHICULO),
                put("/api/admin/vehicles/5").contentType(MediaType.APPLICATION_JSON).content(JSON_VEHICULO),
                patch("/api/admin/vehicles/5/availability")
                        .contentType(MediaType.APPLICATION_JSON).content(JSON_DISPONIBLE),
                delete("/api/admin/vehicles/5"));
    }

    // ------------------------------------------------------ visitante sin sesión

    @Test
    void visitanteSinSesionNoPuedeLeerLoAdministrativo() throws Exception {
        mvc.perform(get("/api/admin/vehicles")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/vehicles/5")).andExpect(status().isUnauthorized());

        verifyNoInteractions(vehicleService);
    }

    @Test
    void visitanteSinSesionNoPuedeEscribirSinTokenCsrf() throws Exception {
        for (MockHttpServletRequestBuilder peticion : escrituras()) {
            mvc.perform(peticion).andExpect(status().isForbidden());
        }

        verifyNoInteractions(vehicleService);
    }

    @Test
    void visitanteSinSesionNoPuedeEscribirNiConTokenCsrfValido() throws Exception {
        for (MockHttpServletRequestBuilder peticion : escrituras()) {
            mvc.perform(peticion.with(conCsrf())).andExpect(status().isUnauthorized());
        }

        verifyNoInteractions(vehicleService);
    }

    // ------------------------------------------------- usuario sin rol de administrador

    @Test
    void usuarioSinRolAdminNoPuedeLeerLoAdministrativo() throws Exception {
        mvc.perform(get("/api/admin/vehicles").session(sesion(Role.USER)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/vehicles/5").session(sesion(Role.USER)))
                .andExpect(status().isForbidden());

        verifyNoInteractions(vehicleService);
    }

    @Test
    void usuarioSinRolAdminNoPuedeEscribirNiConTokenCsrfValido() throws Exception {
        for (MockHttpServletRequestBuilder peticion : escrituras()) {
            mvc.perform(peticion.session(sesion(Role.USER)).with(conCsrf()))
                    .andExpect(status().isForbidden());
        }

        verifyNoInteractions(vehicleService);
    }

    // ------------------------------------------------------------- administrador

    @Test
    void adminPuedeListar() throws Exception {
        when(vehicleService.listarTodos(0, 12))
                .thenReturn(new PageImpl<>(List.of(vehiculo()), PageRequest.of(0, 12), 1));

        mvc.perform(get("/api/admin/vehicles").session(sesion(Role.ADMIN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].name").value("Fiat Cronos"));
    }

    @Test
    void adminPuedeCrearConTokenCsrf() throws Exception {
        when(vehicleService.crear(any())).thenReturn(vehiculo());

        mvc.perform(post("/api/admin/vehicles")
                        .contentType(MediaType.APPLICATION_JSON).content(JSON_VEHICULO)
                        .session(sesion(Role.ADMIN)).with(conCsrf()))
                .andExpect(status().isCreated());

        verify(vehicleService).crear(any());
    }

    @Test
    void adminNoPuedeEscribirSinTokenCsrf() throws Exception {
        for (MockHttpServletRequestBuilder peticion : escrituras()) {
            mvc.perform(peticion.session(sesion(Role.ADMIN))).andExpect(status().isForbidden());
        }

        verifyNoInteractions(vehicleService);
    }

    @Test
    void adminPuedeEliminarConTokenCsrf() throws Exception {
        mvc.perform(delete("/api/admin/vehicles/5").session(sesion(Role.ADMIN)).with(conCsrf()))
                .andExpect(status().isNoContent());

        verify(vehicleService).eliminar(5L);
    }
}