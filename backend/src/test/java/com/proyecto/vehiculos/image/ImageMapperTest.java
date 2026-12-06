package com.proyecto.vehiculos.image;

import com.proyecto.vehiculos.image.dto.ImageResponse;
import com.proyecto.vehiculos.image.dto.PublicImageResponse;
import com.proyecto.vehiculos.storage.StorageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ImageMapperTest {

    private final StorageService almacenamiento = mock(StorageService.class);
    private final ImageMapper mapper = new ImageMapper(almacenamiento);

    private VehicleImage foto;

    @BeforeEach
    void preparar() {
        when(almacenamiento.publicUrl(anyString())).thenAnswer(i -> "https://cdn.test/" + i.getArgument(0));
        foto = new VehicleImage("vehicles/5/abc", 2, true, 3000, 2000);
        ReflectionTestUtils.setField(foto, "id", 11L);
    }

    @Test
    void laRespuestaDeAdminIncluyeIdOrdenPrincipalMedidasYLasTresUrls() {
        ImageResponse r = mapper.admin(foto);

        assertEquals(11L, r.id());
        assertEquals(2, r.displayOrder());
        assertTrue(r.primary());
        assertEquals(3000, r.width());
        assertEquals(2000, r.height());
        assertEquals("https://cdn.test/vehicles/5/abc/large.webp", r.urls().large());
        assertEquals("https://cdn.test/vehicles/5/abc/medium.webp", r.urls().medium());
        assertEquals("https://cdn.test/vehicles/5/abc/thumb.webp", r.urls().thumb());
    }

    @Test
    void laRespuestaPublicaIncluyeMedidasYUrlsPeroNadaInterno() {
        PublicImageResponse r = mapper.publico(foto);

        assertEquals(3000, r.width());
        assertEquals(2000, r.height());
        assertEquals("https://cdn.test/vehicles/5/abc/thumb.webp", r.urls().thumb());
        // PublicImageResponse no tiene campos de id, orden ni principal: no hay nada más que comprobar.
    }
}