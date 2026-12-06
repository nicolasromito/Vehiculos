package com.proyecto.vehiculos.security;

import com.proyecto.vehiculos.common.NotFoundException;
import com.proyecto.vehiculos.image.InvalidImageException;
import com.proyecto.vehiculos.image.VehicleImage;
import com.proyecto.vehiculos.storage.StorageException;
import com.proyecto.vehiculos.user.Role;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.AdditionalMatchers.aryEq;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Solo un administrador con token CSRF puede tocar las fotos de un vehículo. */
class AdminImageSecurityTest extends SecurityTestSupport {

    private static final String BASE = "/api/admin/vehicles/5/images";
    private static final byte[] BYTES = {1, 2, 3};

    // ---------------------------------------------------------------- ayudas

    private static MockMultipartFile archivo() {
        return new MockMultipartFile("file", "foto.jpg", "image/jpeg", BYTES);
    }

    private static VehicleImage foto(long id, int orden, boolean principal) {
        VehicleImage foto = new VehicleImage("vehicles/5/k" + id, orden, principal, 3000, 2000);
        ReflectionTestUtils.setField(foto, "id", id);
        return foto;
    }

    /** Aplica en orden varios ajustes (sesión, CSRF) como uno solo. */
    private static RequestPostProcessor con(RequestPostProcessor... ajustes) {
        return request -> {
            for (RequestPostProcessor ajuste : ajustes) {
                request = ajuste.postProcessRequest(request);
            }
            return request;
        };
    }

    private static RequestPostProcessor conSesion(Role rol) {
        MockHttpSession sesion = sesion(rol);
        return request -> {
            request.setSession(sesion);
            return request;
        };
    }

    /** Ejecuta las cuatro operaciones de fotos con los mismos ajustes y exige el mismo estado en todas. */
    private void lasCuatroOperacionesDan(int estado, RequestPostProcessor ajustes) throws Exception {
        mvc.perform(multipart(BASE).file(archivo()).with(ajustes))
                .andExpect(status().is(estado));
        mvc.perform(delete(BASE + "/11").with(ajustes))
                .andExpect(status().is(estado));
        mvc.perform(put(BASE + "/order").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"imageIds\":[12,11]}").with(ajustes))
                .andExpect(status().is(estado));
        mvc.perform(patch(BASE + "/12/primary").with(ajustes))
                .andExpect(status().is(estado));
    }

    // ------------------------------------------------------------- rechazos

    @Test
    void unVisitanteSinSesionNoPuedeTocarFotosNiConTokenCsrf() throws Exception {
        lasCuatroOperacionesDan(401, conCsrf());

        verifyNoInteractions(vehicleImageService);
    }

    @Test
    void unUsuarioSinRolDeAdministradorNoPuedeTocarFotos() throws Exception {
        lasCuatroOperacionesDan(403, con(conSesion(Role.USER), conCsrf()));

        verifyNoInteractions(vehicleImageService);
    }

    @Test
    void unAdministradorSinTokenCsrfNoPuedeTocarFotos() throws Exception {
        lasCuatroOperacionesDan(403, conSesion(Role.ADMIN));

        verifyNoInteractions(vehicleImageService);
    }

    // -------------------------------------------------- administrador con CSRF

    @Test
    void unAdministradorPuedeSubirUnaFotoYRecibe201() throws Exception {
        when(vehicleImageService.subir(eq(5L), aryEq(BYTES))).thenReturn(foto(11, 1, true));

        mvc.perform(multipart(BASE).file(archivo()).with(con(conSesion(Role.ADMIN), conCsrf())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(11))
                .andExpect(jsonPath("$.displayOrder").value(1))
                .andExpect(jsonPath("$.primary").value(true))
                .andExpect(jsonPath("$.width").value(3000))
                .andExpect(jsonPath("$.height").value(2000))
                .andExpect(jsonPath("$.urls.large").value("https://cdn.test/vehicles/5/k11/large.webp"))
                .andExpect(jsonPath("$.storageKey").doesNotExist());   // la clave interna no se expone
            }

    @Test
    void unAdministradorPuedeBorrarUnaFotoYRecibe204() throws Exception {
        mvc.perform(delete(BASE + "/11").with(con(conSesion(Role.ADMIN), conCsrf())))
                .andExpect(status().isNoContent());

        verify(vehicleImageService).eliminar(5L, 11L);
    }

    @Test
    void unAdministradorPuedeReordenarLasFotos() throws Exception {
        when(vehicleImageService.reordenar(5L, List.of(12L, 11L)))
                .thenReturn(List.of(foto(12, 1, false), foto(11, 2, true)));

        mvc.perform(put(BASE + "/order").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"imageIds\":[12,11]}")
                        .with(con(conSesion(Role.ADMIN), conCsrf())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(12))
                .andExpect(jsonPath("$[1].id").value(11));
    }

    @Test
    void unAdministradorPuedeMarcarLaFotoPrincipal() throws Exception {
        when(vehicleImageService.marcarPrincipal(5L, 12L)).thenReturn(foto(12, 2, true));

        mvc.perform(patch(BASE + "/12/primary").with(con(conSesion(Role.ADMIN), conCsrf())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(12))
                .andExpect(jsonPath("$.primary").value(true));
    }

    // ----------------------------------------------------------------- errores

    @Test
    void unaFotoInvalidaDa400ConElMensajeParaElUsuario() throws Exception {
        when(vehicleImageService.subir(eq(5L), aryEq(BYTES)))
                .thenThrow(new InvalidImageException("La foto es demasiado chica"));

        mvc.perform(multipart(BASE).file(archivo()).with(con(conSesion(Role.ADMIN), conCsrf())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("La foto es demasiado chica"));
    }

    @Test
    void unaFotoOUnVehiculoInexistenteDa404SinDetalles() throws Exception {
        org.mockito.Mockito.doThrow(new NotFoundException("Foto 999 del vehículo 5"))
                .when(vehicleImageService).eliminar(5L, 999L);

        mvc.perform(delete(BASE + "/999").with(con(conSesion(Role.ADMIN), conCsrf())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Recurso no encontrado"))
                .andExpect(content().string(not(containsString("999"))));
    }

    @Test
    void unaFallaDelAlmacenamientoDa500GenericoSinFiltrarDetalles() throws Exception {
        when(vehicleImageService.subir(eq(5L), aryEq(BYTES)))
                .thenThrow(new StorageException("endpoint interno https://secreto.example"));

        mvc.perform(multipart(BASE).file(archivo()).with(con(conSesion(Role.ADMIN), conCsrf())))
                .andExpect(status().isInternalServerError())
                .andExpect(content().string(not(containsString("secreto"))))
                .andExpect(content().string(not(containsString("endpoint"))));
    }

    @Test
    void unaListaDeOrdenSinCampoImageIdsDa400() throws Exception {
        mvc.perform(put(BASE + "/order").contentType(MediaType.APPLICATION_JSON)
                        .content("{}")
                        .with(con(conSesion(Role.ADMIN), conCsrf())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Hay datos inválidos"));

        verifyNoInteractions(vehicleImageService);
    }

    @Test
    void subirSinLaParteFileDa400() throws Exception {
        mvc.perform(multipart(BASE).with(con(conSesion(Role.ADMIN), conCsrf())))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(vehicleImageService);
    }

    @Test
    void subirUnCuerpoQueNoEsMultipartDa415() throws Exception {
        mvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content("{}")
                        .with(con(conSesion(Role.ADMIN), conCsrf())))
                .andExpect(status().isUnsupportedMediaType());

        verifyNoInteractions(vehicleImageService);
    }
}