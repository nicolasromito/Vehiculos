package com.proyecto.vehiculos.security;

import com.proyecto.vehiculos.common.NotFoundException;
import com.proyecto.vehiculos.user.Role;
import com.proyecto.vehiculos.vehicle.CurrencyCode;
import com.proyecto.vehiculos.vehicle.FuelType;
import com.proyecto.vehiculos.vehicle.Transmission;
import com.proyecto.vehiculos.vehicle.Vehicle;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Lo público se ve sin sesión, pero no se puede escribir; y todo lo no previsto está denegado. */
class PublicAccessSecurityTest extends SecurityTestSupport {

    private static Vehicle vehiculo() {
        return new Vehicle("Fiat Cronos", 2022, 45000, FuelType.NAFTA, Transmission.MANUAL,
                new BigDecimal("18500000.00"), CurrencyCode.ARS, "https://ejemplo.com/a");
    }

    private void catalogoVacio() {
        when(vehicleService.listarPublicos(0, 12))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 12), 0));
    }

    // -------------------------------------------------------- lectura pública

    @Test
    void cualquieraPuedeVerElCatalogoSinSesion() throws Exception {
        when(vehicleService.listarPublicos(0, 12))
                .thenReturn(new PageImpl<>(List.of(vehiculo()), PageRequest.of(0, 12), 1));

        mvc.perform(get("/api/public/vehicles"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].name").value("Fiat Cronos"));
    }

    @Test
    void cualquieraPuedeVerLaFichaDeUnVehiculoSinSesion() throws Exception {
        when(vehicleService.obtenerPublico(5L)).thenReturn(vehiculo());

        mvc.perform(get("/api/public/vehicles/5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Fiat Cronos"));
    }

    @Test
    void unVehiculoNoDisponibleDa404() throws Exception {
        when(vehicleService.obtenerPublico(7L)).thenThrow(new NotFoundException("Vehículo público 7"));

        mvc.perform(get("/api/public/vehicles/7"))
                .andExpect(status().isNotFound());
    }

    // ---------------------------------------------- no se puede escribir en lo público

    @Test
    void nadieSinSesionPuedeEscribirEnRutasPublicasNiConTokenCsrf() throws Exception {
        mvc.perform(post("/api/public/vehicles").contentType(MediaType.APPLICATION_JSON).content("{}").with(conCsrf()))
                .andExpect(status().isUnauthorized());
        mvc.perform(put("/api/public/vehicles/5").contentType(MediaType.APPLICATION_JSON).content("{}").with(conCsrf()))
                .andExpect(status().isUnauthorized());
        mvc.perform(delete("/api/public/vehicles/5").with(conCsrf()))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(vehicleService);
    }

    @Test
    void niUnAdministradorPuedeEscribirEnRutasPublicas() throws Exception {
        mvc.perform(post("/api/public/vehicles").contentType(MediaType.APPLICATION_JSON).content("{}")
                        .session(sesion(Role.ADMIN)).with(conCsrf()))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/public/vehicles/5").session(sesion(Role.ADMIN)).with(conCsrf()))
                .andExpect(status().isForbidden());

        verifyNoInteractions(vehicleService);
    }

    // ---------------------------------------------------- todo lo demás, denegado

    @Test
    void unaRutaNoPrevistaEstaDenegadaParaVisitantes() throws Exception {
        mvc.perform(get("/api/otra-cosa")).andExpect(status().isUnauthorized());
    }

    @Test
    void unaRutaNoPrevistaEstaDenegadaIncluidoElAdministrador() throws Exception {
        mvc.perform(get("/api/otra-cosa").session(sesion(Role.ADMIN)))
                .andExpect(status().isForbidden());
    }

    // ---------------------------------------------------------------- sesiones

    @Test
    void unVisitanteAnonimoNoRecibeSesion() throws Exception {
        MvcResult resultado = mvc.perform(get("/api/admin/vehicles"))
                .andExpect(status().isUnauthorized())
                .andReturn();

        assertNull(resultado.getRequest().getSession(false));
    }

    // --------------------------------------------------------------- cabeceras

    @Test
    void lasRespuestasLlevanCabecerasDeSeguridad() throws Exception {
        catalogoVacio();

        mvc.perform(get("/api/public/vehicles"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Security-Policy", "default-src 'none'; frame-ancestors 'none'"))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("Referrer-Policy", "no-referrer"))
                .andExpect(header().doesNotExist("Strict-Transport-Security"));
    }

    @Test
    void porHttpsSeAgregaLaCabeceraHsts() throws Exception {
        catalogoVacio();

        mvc.perform(get("/api/public/vehicles").secure(true))
                .andExpect(status().isOk())
                .andExpect(header().string("Strict-Transport-Security", containsString("max-age=31536000")));
    }
}
