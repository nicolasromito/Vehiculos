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
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyString;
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
    private final VehicleImageService imagenes = mock(VehicleImageService.class);
    private final StorageService almacenamiento = mock(StorageService.class);
    private final MockMvc mvc = MockMvcBuilders
            .standaloneSetup(new AdminVehicleController(servicio, imagenes, new ImageMapper(almacenamiento)))
            .setControllerAdvice(new ApiExceptionHandler())
            .build();

    @BeforeEach
    void prepararAlmacenamiento() {
        when(almacenamiento.publicUrl(anyString())).thenAnswer(i -> "https://cdn.test/" + i.getArgument(0));
    }

    private static Vehicle vehiculo(boolean disponible) {
        Vehicle v = new Vehicle("Fiat Cronos", 2022, 45000, FuelType.NAFTA, Transmission.MANUAL,
                new BigDecimal("18500000.00"), CurrencyCode.ARS, "https://ejemplo.com/a");
        v.setAvailable(disponible);
        ReflectionTestUtils.setField(v, "id", 5L);
        return v;
    }

    private static VehicleImage foto(long id, int orden, boolean principal) {
        VehicleImage f = new VehicleImage("vehicles/5/k" + id, orden, principal, 3000, 2000);
        ReflectionTestUtils.setField(f, "id", id);
        return f;
    }

    // ---------------------------------------------------------------- crear

    @Test
    void crearDevuelve201ConLocationYElVehiculoNoDisponible() throws Exception {
        when(servicio.crear(any())).thenReturn(vehiculo(false));

        mvc.perform(post("/api/admin/vehicles").contentType(MediaType.APPLICATION_JSON).content(JSON_VALIDO))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/admin/vehicles/5"))
                .andExpect(jsonPath("$.id").value(5))
                .andExpect(jsonPath("$.available").value(false))
                .andExpect(jsonPath("$.images").isEmpty());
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
    void actualizarIncluyeLasFotosDelVehiculo() throws Exception {
        when(servicio.actualizar(eq(5L), any())).thenReturn(vehiculo(true));
        when(imagenes.listar(5L)).thenReturn(List.of(foto(11, 1, true)));

        mvc.perform(put("/api/admin/vehicles/5").contentType(MediaType.APPLICATION_JSON).content(JSON_VALIDO))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.images", hasSize(1)))
                .andExpect(jsonPath("$.images[0].id").value(11));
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

    @Test
    void listarIncluyeLasFotosDeCadaVehiculo() throws Exception {
        when(servicio.listarTodos(0, 12))
                .thenReturn(new PageImpl<>(List.of(vehiculo(true)), PageRequest.of(0, 12), 1));
        when(imagenes.listarPorVehiculo(anyCollection()))
                .thenReturn(Map.of(5L, List.of(foto(11, 1, true), foto(12, 2, false))));

        mvc.perform(get("/api/admin/vehicles"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].images", hasSize(2)))
                .andExpect(jsonPath("$.content[0].images[1].id").value(12));
    }

    // ---------------------------------------------------------------- detalle

    @Test
    void obtenerIncluyeTodasLasFotosConSuIdOrdenYUrls() throws Exception {
        when(servicio.obtener(5L)).thenReturn(vehiculo(true));
        when(imagenes.listar(5L)).thenReturn(List.of(foto(11, 1, true), foto(12, 2, false)));

        mvc.perform(get("/api/admin/vehicles/5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.images", hasSize(2)))
                .andExpect(jsonPath("$.images[0].id").value(11))
                .andExpect(jsonPath("$.images[0].primary").value(true))
                .andExpect(jsonPath("$.images[1].displayOrder").value(2))
                .andExpect(jsonPath("$.images[1].urls.thumb").value("https://cdn.test/vehicles/5/k12/thumb.webp"));
    }

    // -------------------------------------------------------------- seguridad

    @Test
    void elControladorExigeElRolAdmin() {
        PreAuthorize anotacion = AdminVehicleController.class.getAnnotation(PreAuthorize.class);

        assertNotNull(anotacion);
        assertEquals("hasRole('ADMIN')", anotacion.value());
    }
}