package com.proyecto.vehiculos.image;

import com.proyecto.vehiculos.image.dto.ImageResponse;
import com.proyecto.vehiculos.image.dto.ReorderRequest;
import com.proyecto.vehiculos.storage.StorageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.AdditionalMatchers.aryEq;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class AdminVehicleImageControllerTest {

    private final VehicleImageService servicio = mock(VehicleImageService.class);
    private final StorageService almacenamiento = mock(StorageService.class);
    private final AdminVehicleImageController controlador =
            new AdminVehicleImageController(servicio, new ImageMapper(almacenamiento));

    @BeforeEach
    void preparar() {
        when(almacenamiento.publicUrl(anyString())).thenAnswer(i -> "https://cdn.test/" + i.getArgument(0));
    }

    private static VehicleImage foto(long id, int orden, boolean principal) {
        VehicleImage foto = new VehicleImage("vehicles/5/k" + id, orden, principal, 3000, 2000);
        ReflectionTestUtils.setField(foto, "id", id);
        return foto;
    }

    // ------------------------------------------------------------------- subir

    @Test
    void subirEntregaLosBytesAlServicioYDevuelveLaFotoCreadaConSusUrls() {
        byte[] bytes = {1, 2, 3};
        MockMultipartFile archivo = new MockMultipartFile("file", "cualquiera.jpg", "image/jpeg", bytes);
        when(servicio.subir(eq(5L), aryEq(bytes))).thenReturn(foto(11, 1, true));

        ImageResponse respuesta = controlador.subir(5L, archivo);

        assertEquals(11L, respuesta.id());
        assertEquals(1, respuesta.displayOrder());
        assertTrue(respuesta.primary());
        assertEquals(3000, respuesta.width());
        assertEquals(2000, respuesta.height());
        assertEquals("https://cdn.test/vehicles/5/k11/thumb.webp", respuesta.urls().thumb());
    }

    @Test
    void subirConArchivoVacioDaErrorYNoLlamaAlServicio() {
        MockMultipartFile vacio = new MockMultipartFile("file", "a.jpg", "image/jpeg", new byte[0]);

        assertThrows(InvalidImageException.class, () -> controlador.subir(5L, vacio));

        verifyNoInteractions(servicio);
    }

    @Test
    void subirSiNoSePuedeLeerElArchivoDaErrorDeFotoInvalida() throws IOException {
        MultipartFile roto = mock(MultipartFile.class);
        when(roto.isEmpty()).thenReturn(false);
        when(roto.getBytes()).thenThrow(new IOException("disco"));

        assertThrows(InvalidImageException.class, () -> controlador.subir(5L, roto));

        verifyNoInteractions(servicio);
    }

    // ---------------------------------------------------------------- eliminar

    @Test
    void eliminarDelegaEnElServicio() {
        controlador.eliminar(5L, 11L);

        verify(servicio).eliminar(5L, 11L);
    }

    // --------------------------------------------------------------- reordenar

    @Test
    void reordenarDevuelveLasFotosEnElOrdenQueDaElServicio() {
        VehicleImage a = foto(11, 2, true);
        VehicleImage b = foto(12, 1, false);
        when(servicio.reordenar(5L, List.of(12L, 11L))).thenReturn(List.of(b, a));

        List<ImageResponse> respuesta = controlador.reordenar(5L, new ReorderRequest(List.of(12L, 11L)));

        assertEquals(List.of(12L, 11L), respuesta.stream().map(ImageResponse::id).toList());
    }

    // --------------------------------------------------------- marcarPrincipal

    @Test
    void marcarPrincipalDevuelveLaFotoMarcada() {
        when(servicio.marcarPrincipal(5L, 12L)).thenReturn(foto(12, 2, true));

        ImageResponse respuesta = controlador.marcarPrincipal(5L, 12L);

        assertEquals(12L, respuesta.id());
        assertTrue(respuesta.primary());
    }
}