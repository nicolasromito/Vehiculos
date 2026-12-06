package com.proyecto.vehiculos.image;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

class ImageEncoderTest {

    private final ImageEncoder encoder = new ImageEncoder();

    @Test
    void escribeUnWebpValidoConLasDimensionesCorrectas() throws IOException {
        byte[] webp = encoder.toWebp(TestImages.gradient(200, 100, BufferedImage.TYPE_INT_RGB), 0.8f);

        assertThat(new String(webp, 0, 4, StandardCharsets.US_ASCII)).isEqualTo("RIFF");
        assertThat(new String(webp, 8, 4, StandardCharsets.US_ASCII)).isEqualTo("WEBP");
        BufferedImage leida = ImageIO.read(new ByteArrayInputStream(webp));
        assertThat(leida.getWidth()).isEqualTo(200);
        assertThat(leida.getHeight()).isEqualTo(100);
    }

    @Test
    void unaCalidadMasBajaGeneraUnArchivoMasChico() {
        BufferedImage ruido = TestImages.noise(400, 300, 42L);

        byte[] baja = encoder.toWebp(ruido, 0.3f);
        byte[] alta = encoder.toWebp(ruido, 0.9f);

        assertThat(baja.length).isLessThan(alta.length);
    }

    @Test
    void rechazaCalidadFueraDeRango() {
        BufferedImage img = TestImages.gradient(50, 50, BufferedImage.TYPE_INT_RGB);

        assertThatThrownBy(() -> encoder.toWebp(img, 1.5f)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> encoder.toWebp(img, -0.1f)).isInstanceOf(IllegalArgumentException.class);
    }
}