package com.proyecto.vehiculos.vehicle;

import com.proyecto.vehiculos.common.ApiExceptionHandler;
import com.proyecto.vehiculos.common.NotFoundException;
import com.proyecto.vehiculos.image.ImageMapper;
import com.proyecto.vehiculos.image.VehicleImage;
import com.proyecto.vehiculos.image.VehicleImageService;
import com.proyecto.vehiculos.storage.StorageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PublicVehicleControllerTest {

    private final VehicleService servicio = mock(VehicleService.class);
    private final VehicleImageService imagenes = mock(VehicleImageService.class);
    private final StorageService almacenamiento = mock(StorageService.class);
    private final MockMvc mvc = MockMvcBuilders
            .standaloneSetup(new PublicVehicleController(servicio, imagenes, new ImageMapper(almacenamiento)))
            .setControllerAdvice(new ApiExceptionHandler())
            .build();

    @BeforeEach
    void prepararAlmacenamiento() {
        when(almacenamiento.publicUrl(anyString())).thenAnswer(i -> "https://cdn.test/" + i.getArgument(0));
    }

    private static Vehicle vehiculo() {
        return new Vehicle("Fiat Cronos", 2022, 45000, FuelType.NAFTA, Transmission.MANUAL,
                new BigDecimal("18500000.00"), CurrencyCode.ARS, "https://ejemplo.com/a");
    }

    private static Vehicle vehiculoConId(long id) {
        Vehicle v = vehiculo();
        ReflectionTestUtils.setField(v, "id", id);
        return v;
    }

    private static VehicleImage foto(long id, int orden, boolean principal) {
        VehicleImage f = new VehicleImage("vehicles/5/k" + id, orden, principal, 3000, 2000);
        ReflectionTestUtils.setField(f, "id", id);
        return f;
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
    void listarIncluyeLaPortadaDeCadaVehiculo() throws Exception {
        when(servicio.listarPublicos(0, 12))
                .thenReturn(new PageImpl<>(List.of(vehiculoConId(5)), PageRequest.of(0, 12), 1));
        when(imagenes.portadas(anyCollection())).thenReturn(Map.of(5L, foto(11, 1, true)));

        mvc.perform(get("/api/public/vehicles"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].cover.urls.thumb").value("https://cdn.test/vehicles/5/k11/thumb.webp"))
                .andExpect(jsonPath("$.content[0].cover.urls.medium").value("https://cdn.test/vehicles/5/k11/medium.webp"))
                .andExpect(jsonPath("$.content[0].cover.width").value(3000))
                .andExpect(jsonPath("$.content[0].cover.id").doesNotExist())
                .andExpect(jsonPath("$.content[0].cover.primary").doesNotExist());
    }

    @Test
    void unVehiculoSinFotosSeListaSinPortada() throws Exception {
        when(servicio.listarPublicos(0, 12))
                .thenReturn(new PageImpl<>(List.of(vehiculoConId(5)), PageRequest.of(0, 12), 1));
        when(imagenes.portadas(anyCollection())).thenReturn(Map.of());

        mvc.perform(get("/api/public/vehicles"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].name").value("Fiat Cronos"))
                .andExpect(jsonPath("$.content[0].cover").doesNotExist());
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
    void obtenerIncluyeTodasLasFotosEnOrdenSinDatosInternos() throws Exception {
        when(servicio.obtenerPublico(5L)).thenReturn(vehiculoConId(5));
        when(imagenes.listar(5L)).thenReturn(List.of(foto(12, 1, false), foto(11, 2, true)));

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
    void obtenerUnVehiculoNoDisponibleDevuelve404SinConsultarFotos() throws Exception {
        when(servicio.obtenerPublico(7L)).thenThrow(new NotFoundException("Vehículo público 7"));

        mvc.perform(get("/api/public/vehicles/7"))
                .andExpect(status().isNotFound());

        verifyNoInteractions(imagenes);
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