package com.proyecto.vehiculos.vehicle;

import com.proyecto.vehiculos.common.ApiExceptionHandler;
import com.proyecto.vehiculos.common.NotFoundException;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PublicVehicleControllerTest {

    private final VehicleService servicio = mock(VehicleService.class);
    private final MockMvc mvc = MockMvcBuilders
            .standaloneSetup(new PublicVehicleController(servicio))
            .setControllerAdvice(new ApiExceptionHandler())
            .build();

    private static Vehicle vehiculo() {
        return new Vehicle("Fiat Cronos", 2022, 45000, FuelType.NAFTA, Transmission.MANUAL,
                new BigDecimal("18500000.00"), CurrencyCode.ARS, "https://ejemplo.com/a");
    }

    @Test
    void listarUsaPaginaCeroYDoceElementosPorDefecto() throws Exception {
        when(servicio.listarPublicos(0, 12)).thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 12), 0));

        mvc.perform(get("/api/public/vehicles"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(12))
                .andExpect(jsonPath("$.totalElements").value(0));

        verify(servicio).listarPublicos(0, 12);
    }

    @Test
    void listarPasaLosParametrosDePaginacionAlServicio() throws Exception {
        when(servicio.listarPublicos(2, 5)).thenReturn(new PageImpl<>(List.of(), PageRequest.of(2, 5), 0));

        mvc.perform(get("/api/public/vehicles").param("page", "2").param("size", "5"))
                .andExpect(status().isOk());

        verify(servicio).listarPublicos(2, 5);
    }

    @Test
    void listarDevuelveSoloLosDatosPublicos() throws Exception {
        when(servicio.listarPublicos(0, 12))
                .thenReturn(new PageImpl<>(List.of(vehiculo()), PageRequest.of(0, 12), 1));

        mvc.perform(get("/api/public/vehicles"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].name").value("Fiat Cronos"))
                .andExpect(jsonPath("$.content[0].year").value(2022))
                .andExpect(jsonPath("$.content[0].fuelType").value("NAFTA"))
                .andExpect(jsonPath("$.content[0].publicationUrl").value("https://ejemplo.com/a"))
                .andExpect(jsonPath("$.content[0].available").doesNotExist())
                .andExpect(jsonPath("$.content[0].createdAt").doesNotExist())
                .andExpect(jsonPath("$.content[0].updatedAt").doesNotExist());
    }

    @Test
    void obtenerDevuelveElVehiculo() throws Exception {
        when(servicio.obtenerPublico(5L)).thenReturn(vehiculo());

        mvc.perform(get("/api/public/vehicles/5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Fiat Cronos"))
                .andExpect(jsonPath("$.available").doesNotExist());
    }

    @Test
    void obtenerUnVehiculoNoDisponibleDevuelve404() throws Exception {
        when(servicio.obtenerPublico(7L)).thenThrow(new NotFoundException("Vehículo público 7"));

        mvc.perform(get("/api/public/vehicles/7"))
                .andExpect(status().isNotFound());
    }

    @Test
    void unIdNoNumericoDevuelve400() throws Exception {
        mvc.perform(get("/api/public/vehicles/abc"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void unTamanoNoNumericoDevuelve400() throws Exception {
        mvc.perform(get("/api/public/vehicles").param("size", "mucho"))
                .andExpect(status().isBadRequest());
    }
}