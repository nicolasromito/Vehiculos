package com.proyecto.vehiculos.image;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

/**
 * Prueba de humo: confirma que el entorno puede leer JPEG/PNG (JDK)
 * y escribir/leer WebP (librería nativa). Si falla, el problema es de entorno,
 * no de nuestro código.
 */
class WebpSupportTest {

    private static BufferedImage sampleImage(int width, int height) {
        BufferedImage img = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(Color.ORANGE);
        g.fillRect(0, 0, width, height);
        g.setColor(Color.BLUE);
        g.fillOval(width / 4, height / 4, width / 2, height / 2);
        g.dispose();
        return img;
    }

    @Test
    void existeUnEscritorYUnLectorWebp() {
        assertThat(ImageIO.getImageWritersByMIMEType("image/webp").hasNext()).isTrue();
        assertThat(ImageIO.getImageReadersByMIMEType("image/webp").hasNext()).isTrue();
    }

    @Test
    void elJdkLeeJpegYPng() {
        assertThat(ImageIO.getImageReadersByFormatName("jpeg").hasNext()).isTrue();
        assertThat(ImageIO.getImageReadersByFormatName("png").hasNext()).isTrue();
    }

    @Test
    void escribeUnWebpValidoYSePuedeLeerDeNuevo() throws IOException {
        BufferedImage original = sampleImage(120, 80);
        ByteArrayOutputStream out = new ByteArrayOutputStream();

        boolean escrito = ImageIO.write(original, "webp", out);

        assertThat(escrito).isTrue();
        byte[] bytes = out.toByteArray();
        assertThat(bytes.length).isGreaterThan(12);
        // Un archivo WebP empieza con "RIFF" y tiene "WEBP" en los bytes 8 a 11
        assertThat(new String(bytes, 0, 4, StandardCharsets.US_ASCII)).isEqualTo("RIFF");
        assertThat(new String(bytes, 8, 4, StandardCharsets.US_ASCII)).isEqualTo("WEBP");

        BufferedImage leida = ImageIO.read(new ByteArrayInputStream(bytes));
        assertThat(leida).isNotNull();
        assertThat(leida.getWidth()).isEqualTo(120);
        assertThat(leida.getHeight()).isEqualTo(80);
    }
}